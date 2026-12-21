package app.redacted.reader.reader

import androidx.compose.ui.test.onAllNodesWithText
import app.redacted.reader.model.Block
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Acs
import app.redacted.reader.model.Article
import app.redacted.reader.model.ClassLabel
import app.redacted.reader.model.DisruptionClass
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.model.RiskClass
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassBarTest : ScreenTest() {
    private val acs = Acs(ObjectClass.EUCLID, 2, null, DisruptionClass.VLAM, RiskClass.CAUTION)

    private fun read(article: Article) = screen.setContent {
        RedactedTheme { ReadingPage("SCP-173", ReaderState.Shown(article), ReaderSettings(), {}, {}, {}, {}, {}, {}) }
    }

    @Test
    fun `the page starts with the class, disruption and risk`() {
        read(Lamp.copy(acs = acs))
        // The words drawn on the tiles are in the screen pictures; a screen reader hears them written out.
        screen.onNode(hasClickAction() and hasContentDescription("Class: Euclid. Disruption: Vlam, 2 of 5. Risk: Caution, 2 of 5. How dangerous?"))
            .assertIsDisplayed().assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `tapping them explains each, and the cross closes it`() {
        read(Lamp.copy(acs = acs))
        screen.onNode(hasContentDescription("Class:", substring = true)).performClick()
        screen.onNodeWithText("How dangerous?").assertIsDisplayed()
        listOf("Disruption: Vlam, 2 of 5", "Noticed by a few people", "Risk: Caution, 2 of 5", "Can hurt you, but slowly.", "Has to be watched")
            .forEach { screen.onNodeWithText(it).assertIsDisplayed() }
        screen.onNodeWithContentDescription("Close").performClick()
        screen.waitForIdle()
        screen.onNodeWithText("How dangerous?").assertDoesNotExist()
    }

    @Test
    fun `an esoteric class shows the name its page gives it`() {
        read(Lamp.copy(classes = listOf(ClassLabel(ObjectClass.ESOTERIC, "Thaumiel")), acs = Acs(ObjectClass.ESOTERIC, 5, "Thaumiel", null, RiskClass.DANGER)))
        screen.onNode(hasContentDescription("Class: Thaumiel. Risk: Danger, 4 of 5. How dangerous?")).assertIsDisplayed()
    }

    @Test
    fun `a page without the bar has no tiles`() {
        read(Lamp)
        screen.onNode(hasContentDescription("Class:", substring = true)).assertDoesNotExist()
    }

    @Test
    fun `bars in the text show where they are, each once`() {
        val later = Acs(ObjectClass.KETER, 5, null, DisruptionClass.AMIDA, RiskClass.CRITICAL)
        read(Lamp.copy(acs = acs, blocks = listOf(Block.ClassBar(acs), text("It changed.")) + Lamp.blocks + Block.ClassBar(later)))
        screen.onAllNodes(hasContentDescription("Class: Euclid", substring = true)).assertCountEquals(1)
        screen.onNodeWithTag("article").performScrollToIndex(Lamp.blocks.size + 2)
        screen.onNode(hasContentDescription("Class: Keter. Disruption: Amida, 5 of 5. Risk: Critical, 5 of 5. How dangerous?")).assertIsDisplayed().performClick()
        screen.onNodeWithText("Risk: Critical, 5 of 5").assertIsDisplayed()
    }

    @Test
    fun `a disruption or risk outside the system shows its word, without a level`() {
        read(Lamp.copy(acs = Acs(ObjectClass.KETER, 3, disruptionName = "Glimmer", riskName = "Murky")))
        screen.onNode(hasContentDescription("Class: Keter. Disruption: Glimmer. Risk: Murky. How dangerous?")).assertIsDisplayed().performClick()
        screen.onNodeWithText("Disruption: Glimmer").assertIsDisplayed()
        screen.onNodeWithText("Risk: Murky").assertIsDisplayed()
        screen.onAllNodesWithText("The page’s own scale.").assertCountEquals(2)
    }

    @Test
    fun `a bar the page keeps in a fold stays in the fold`() {
        read(Lamp.copy(acs = acs, blocks = Lamp.blocks + Block.Collapsible("+ Open", "- Close", listOf(Block.ClassBar(acs)))))
        screen.onNode(hasContentDescription("Class:", substring = true)).assertDoesNotExist()
    }

    @Test
    fun `the card's cross sits at its edge, however short its lines`() {
        screen.setContent { RedactedTheme { Box(Modifier.width(400.dp)) { DangerContent(acs) {} } } }
        val cross = screen.onNodeWithContentDescription("Close").fetchSemanticsNode().boundsInRoot
        assertTrue("$cross", with(screen.density) { 400.dp.toPx() } - cross.right < with(screen.density) { 24.dp.toPx() })
    }
}
