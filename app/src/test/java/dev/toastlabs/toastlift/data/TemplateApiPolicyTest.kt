package dev.toastlabs.toastlift.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TemplateApiPolicyTest {

    @Test
    fun buildTypeGateAllowsOnlyDebugAndZstore() {
        assertTrue(TemplateApiPolicy.isBuildTypeAllowed("debug"))
        assertTrue(TemplateApiPolicy.isBuildTypeAllowed("zstore"))
        assertFalse(TemplateApiPolicy.isBuildTypeAllowed("release"))
        assertFalse(TemplateApiPolicy.isBuildTypeAllowed("staging"))
        assertFalse(TemplateApiPolicy.isBuildTypeAllowed(""))
    }

    @Test
    fun callerUidGateAllowsOnlyShellRootAndSelf() {
        val myUid = 10234
        assertTrue(TemplateApiPolicy.isCallerUidAllowed(TemplateApiPolicy.SHELL_UID, myUid))
        assertTrue(TemplateApiPolicy.isCallerUidAllowed(TemplateApiPolicy.ROOT_UID, myUid))
        assertTrue(TemplateApiPolicy.isCallerUidAllowed(myUid, myUid))
        assertFalse(TemplateApiPolicy.isCallerUidAllowed(10235, myUid))
        assertFalse(TemplateApiPolicy.isCallerUidAllowed(1000, myUid))
    }
}
