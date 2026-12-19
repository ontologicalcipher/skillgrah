package com.example

import com.example.core.network.PublicTrainerDto
import com.example.core.validation.InputValidator
import com.example.domain.model.GrantStatus
import com.example.domain.model.InterviewRubric
import com.example.domain.model.OfficialCatalogSeed
import com.example.domain.model.PublicMentor
import com.example.domain.model.PublicMentorSkillGrant
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SkillgrahCoreTest {

    @Test
    fun `indian phone and email normalization matches flask contact_key`() {
        assertEquals("+919876543210", InputValidator.normalizeContactKey("9876543210"))
        assertEquals("+919876543210", InputValidator.normalizeContactKey("+91 98765 43210"))
        assertEquals("+919876543210", InputValidator.normalizeContactKey("09876543210"))
        assertEquals("asha@example.com", InputValidator.normalizeContactKey("  Asha@Example.COM "))
        assertNull(InputValidator.normalizeContactKey("12345"))
        assertNull(InputValidator.normalizeContactKey("not-an-email"))
    }

    @Test
    fun `public registration strictly rejects admin role`() {
        assertTrue(InputValidator.isAllowedPublicRegistrationRole("learner"))
        assertTrue(InputValidator.isAllowedPublicRegistrationRole("trainer"))
        assertFalse(InputValidator.isAllowedPublicRegistrationRole("admin"))
        assertFalse(InputValidator.isAllowedPublicRegistrationRole("superadmin"))
    }

    @Test
    fun `markup and password validation match security policy`() {
        assertTrue(InputValidator.hasUnsafeMarkup("<script>alert(1)</script>"))
        assertTrue(InputValidator.hasUnsafeMarkup("javascript:alert(1)"))
        assertFalse(InputValidator.hasUnsafeMarkup("Arts & Crafts"))
        assertNotNull(InputValidator.validatePassword("short"))
        assertNull(InputValidator.validatePassword("a-strong-12-char-pass"))
    }

    @Test
    fun `evidence file validation enforces mime and 5mb limit`() {
        assertNull(InputValidator.validateEvidenceFile("image/png", 1024L))
        assertNull(InputValidator.validateEvidenceFile("application/pdf", 2_000_000L))
        assertNotNull(InputValidator.validateEvidenceFile("application/x-msdownload", 1024L))
        assertNotNull(InputValidator.validateEvidenceFile("image/jpeg", 6L * 1024L * 1024L))
    }

    @Test
    fun `mentor grant enforcement is strictly scoped to exact skill and level`() {
        val mentor = PublicMentor(
            id = 10,
            displayName = "Ravi",
            bio = "Python instructor",
            city = "Indore",
            grants = listOf(
                PublicMentorSkillGrant(
                    skillId = "intro-python",
                    skillTitle = "Introduction to Python",
                    level = "Beginner",
                    formats = listOf("at_home", "online"),
                    status = GrantStatus.APPROVED
                ),
                PublicMentorSkillGrant(
                    skillId = "graphic-design",
                    skillTitle = "Graphic design fundamentals",
                    level = "Beginner",
                    formats = listOf("online"),
                    status = GrantStatus.SUSPENDED
                )
            )
        )
        assertTrue(mentor.isApprovedFor("intro-python", "Beginner"))
        assertFalse("Python Beginner must NOT approve Intermediate", mentor.isApprovedFor("intro-python", "Intermediate"))
        assertFalse("Python Beginner must NOT approve Advanced", mentor.isApprovedFor("intro-python", "Advanced"))
        assertFalse("Suspended grant must NOT be considered approved", mentor.isApprovedFor("graphic-design", "Beginner"))
        assertFalse("Unlisted subject must NOT be approved", mentor.isApprovedFor("home-cooking", "Beginner"))
    }

    @Test
    fun `interview rubric requires all 5 scores and rationale`() {
        val valid = InterviewRubric(4, 5, 4, 4, 5, "Live demo reviewed", "Demonstrated strong fundamentals.", GrantStatus.APPROVED)
        assertTrue(valid.isValid())

        val missingRationale = valid.copy(rationale = "ok")
        assertFalse(missingRationale.isValid())

        val invalidScore = valid.copy(safetyAndSuitability = 0)
        assertFalse(invalidScore.isValid())

        val invalidOutcome = valid.copy(outcome = GrantStatus.PENDING)
        assertFalse(invalidOutcome.isValid())
    }

    @Test
    fun `official catalog seed matches flask 7 categories and 14 skills`() {
        assertEquals(7, OfficialCatalogSeed.categories.size)
        assertEquals(14, OfficialCatalogSeed.skills.size)
        assertTrue(OfficialCatalogSeed.skills.all { it.durationHoursMin == null && it.durationHoursMax == null })
    }

    @Test
    fun `moshi parses legacy flask public trainer json contract`() {
        val json = """
            {"id":1,"display_name":"Ravi Teaches","bio":"Programming","city":"Indore","skills":[{"id":"intro-python","title":"Introduction to Python","formats":["online"]}]}
        """.trimIndent()
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val dto = moshi.adapter(PublicTrainerDto::class.java).fromJson(json)
        assertNotNull(dto)
        assertEquals("Ravi Teaches", dto?.displayName)
        assertEquals("intro-python", dto?.skills?.first()?.id)
        assertEquals(listOf("online"), dto?.skills?.first()?.formats)
    }
}
