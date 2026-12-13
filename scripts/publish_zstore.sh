#!/usr/bin/env bash
# Only run on the operator host. The independent Zstore verifier owns candidate validation.
set -euo pipefail
umask 077
cd "$(dirname "$0")/.."
commit="$(git rev-parse HEAD)"
short="$(git rev-parse --short=8 HEAD)"
version="$(cat version.txt)"
base="toastlift-v$version-$short"
candidate="$PWD/dist/$base"
package=dev.toastlabs.toastlift.zstore
operator="$(realpath ../zstore)"
config="$HOME/.config/zstore/server.toml"
token="$HOME/.config/zstore/credentials/operator.token"
server=http://127.0.0.1:8380
identity="${ZSTORE_OPERATOR_IDENTITY:-}"
if [[ -z "$identity" ]]; then
    identity="$(sed -n 's/^allowed_identities *= *//p' "$config" | jq -er 'select(length == 1) | .[0]')"
fi
: "${identity:?Set the Zstore operator identity}"
ctl="$operator/bin/zstorectl"
[[ "$(git branch --show-current)" == main && -z "$(git status --porcelain)" && "$commit" == "$(git rev-parse origin/main)" ]]
[[ "$(jq -r '.source.commit' "$candidate/toastlift-zstore-provenance.json")" == "$commit" ]]
grep -Fxq "  notesFile: release-$version.md" catalog/manifest.yaml
[[ -f "$token" && "$(stat -c %a "$token")" == 600 ]]
curl -fsS "$server/health/ready" >/dev/null
verification="$("$operator/scripts/verify-toastlift-candidate.sh" "$candidate")"
jq -e --arg commit "$commit" '.verified and .sourceCommit == $commit' <<<"$verification" >/dev/null
state="$HOME/.local/state/zstore/toastlift-publications/$(jq -er .candidateSha256 <<<"$verification")"
channel="${1:-draft}"
if [[ "$channel" == canary || "$channel" == stable ]]; then
    digest="$(sha256sum "dist/$base.apk" | cut -d' ' -f1)"
    cmp "$candidate/toastlift-zstore-provenance.json" "$state/source-provenance.json"
    release="$(jq -er --arg digest "$digest" 'select(.apkSha256 == $digest) | .release.id' "$state/release.json")"
    [[ "$channel" == canary || -s "$state/canary.json" ]]
    auth=(--server "$server" --identity "$identity" --credential-file "$token")
    "$ctl" promote "$release" --channel "$channel" "${auth[@]}" >/dev/null
    "$ctl" catalog --channel "$channel" "${auth[@]}" |
        jq -e --arg pkg "$package" --arg id "$release" --arg digest "$digest" '
            .. | objects | select(.app.packageName? == $pkg and .release.id == $id and
            .artifactSha256 == $digest and .release.state == "published") |
            {releaseId:.release.id, channel:.release.channel, versionCode:.release.versionCode,
             versionName:.release.versionName, artifactSha256, signerSha256}
        ' | tee "$state/$channel.json"
    exit
fi
[[ "$channel" == draft ]]
previous="$("$ctl" catalog --channel stable --server "$server" --identity "$identity" --credential-file "$token" |
    jq -ce --arg pkg "$package" '.. | objects | select(.app.packageName? == $pkg) | {signerSha256, code:.release.versionCode}')"
jq -e --argjson prev "$previous" '.versionCode > $prev.code' <<<"$verification" >/dev/null
mkdir -p "$(dirname "$state")"
mkdir "$state" || { echo 'Candidate already processed. Inspect the existing record before retrying.' >&2; exit 1; }
cp "$candidate/toastlift-zstore-provenance.json" "$state/source-provenance.json"
signed="$state/$base.apk"
"$ctl" sign "$candidate/app-zstore-unsigned.apk" --package "$package" --config "$config" \
    --alias toastlift-zstore --output "$signed" > "$state/sign.json"
"$ctl" inspect "$signed" --config "$config" > "$state/inspection.json"
digest="$(sha256sum "$signed" | cut -d' ' -f1)"
jq -e --argjson source "$verification" --argjson prev "$previous" --arg digest "$digest" '
    .packageName == $source.packageName and .versionName == $source.versionName and
    .versionCode == $source.versionCode and .debuggable and .sha256 == $digest and
    (.signerSha256 | test("^[0-9a-f]{64}$")) and .signerSha256 == $prev.signerSha256
' "$state/inspection.json"
install -m 0600 "$signed" "dist/$base.apk"
"$ctl" publish "$signed" --config "$config" --metadata "$PWD/catalog/manifest.yaml" \
    --server "$server" --identity "$identity" --credential-file "$token" --draft > "$state/release.json"
jq -e --arg digest "$digest" 'select(.apkSha256 == $digest and .state == "draft") |
    {releaseId:.release.id, apkSha256, signerSha256, state}' "$state/release.json"
