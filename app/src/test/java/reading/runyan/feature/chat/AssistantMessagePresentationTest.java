package reading.runyan.feature.chat;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class AssistantMessagePresentationTest {

    @Test
    public void showsReasoningOnlyBeforeAnswerStarts() {
        assertTrue(AssistantMessagePresentation.shouldShowReasoning("思考中", null));
        assertTrue(AssistantMessagePresentation.shouldShowReasoning("思考中", ""));

        assertFalse(AssistantMessagePresentation.shouldShowReasoning("思考中", "正式回答"));
        assertFalse(AssistantMessagePresentation.shouldShowReasoning("", ""));
        assertFalse(AssistantMessagePresentation.shouldShowReasoning(null, null));
    }

    @Test
    public void cleanAnswerMarkdown_hidesOnlyRepeatedNullGarbage() {
        assertEquals("", AssistantMessagePresentation.cleanAnswerMarkdown("nullnullnull"));
        assertEquals("", AssistantMessagePresentation.cleanAnswerMarkdown(" null\nnull "));
        assertEquals("包含 null 的正常回答",
                AssistantMessagePresentation.cleanAnswerMarkdown("包含 null 的正常回答"));
    }
}
