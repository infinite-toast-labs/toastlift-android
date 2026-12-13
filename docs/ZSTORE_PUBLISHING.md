# ToastLift private Zstore release

Zstore receives its own Android variant rather than repackaging `debug`,
`staging`, or Play `release`. The result is a debuggable universal APK with the
Zstore-specific feature configuration, no embedded AI credentials, and no AppReveal
server. Gemini exercise search and custom exercise generation use an API key entered on
the device and send the request and exercise taxonomy/catalog to Google; the
variant declares INTERNET permission. Its package is
`dev.toastlabs.toastlift.zstore`, so a Zstore install can coexist with both local
development and a future Google Play install.

## Build contract

```bash
make verify-zstore-candidate
```

The output is
`app/build/outputs/apk/zstore/app-zstore-unsigned.apk`. It must remain unsigned:
the private Zstore operator host owns a distinct, long-lived ToastLift key and
signs only after independently checking package, version, permissions, digest,
and provenance. Never reuse an Android debug, staging, Play upload, or Play
app-signing key.

Every update advances `version.txt`. ToastLift's normal mapping remains the
store's ordering rule: `major * 1,000,000 + minor * 1,000 + patch`. A published
package/versionCode pair is immutable.

## Candidate handoff

The public ToastLift CI builds and verifies this variant but deliberately never
uploads its APK. Candidate artifacts belong only on the private Zstore operator
host. From a clean checkout at the reviewed immutable commit, build and verify
the candidate, then write its checksum and provenance into a protected handoff
directory:

```bash
make verify-zstore-candidate
scripts/write_zstore_provenance.sh \
  app/build/outputs/apk/zstore/app-zstore-unsigned.apk \
  "$(git rev-parse HEAD)" \
  "$(sed -n 's/^APPREVEAL_COMMIT=//p' ci/android-ci.env)" \
  /path/to/private-zstore-handoff
cp app/build/outputs/apk/zstore/app-zstore-unsigned.apk \
  /path/to/private-zstore-handoff/
```

The trusted Zstore host independently verifies that bundle without executing
source from it, signs with the managed per-app key, and creates a draft release.

On the trusted operator host, `make zstore-draft` runs `make ship-apk`, verifies
the candidate with the sibling Zstore checkout, checks version and pinned signer,
and creates a private draft using this repository’s catalog. It requires the
configured operator identity (or a single allowed identity), the existing managed
key and the local credential file. It never generates keys or promotes a draft.
Keep the returned release ID and verify the digest before promotion.

Promotion follows the staged path from draft to `make zstore-canary`, device
verification when available, then `make zstore-stable`. The promotion targets
read the signed draft receipt for the current commit and verify the live
catalog. Follow the operator guide and record any unavailable device checks
in the release notes. The first managed install may require uninstalling an older
ad-hoc package because backward signer compatibility is intentionally not part of
this first release. Once the Zstore signer is pinned, preserve it for all future
in-place updates and keep its encrypted off-container backup current.
