package reading.runyan.data.llm.request;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Collections;

import okhttp3.Request;
import okio.Buffer;
import reading.runyan.data.llm.LlmConversation;

public final class OpenAiRequestBuilderTest {

    private static final class CapturingHandler implements LlmRequestBuilder.EventHandler {
        String content = "";
        String reasoning = "";

        @Override
        public void onContentDelta(String delta) {
            content += delta;
        }

        @Override
        public void onReasoningDelta(String delta) {
            reasoning += delta;
        }

        @Override
        public void onFinishReason(String reason) {
            // no-op
        }
    }

    @Test
    public void build_usesOpenCodeGoChatCompletionsEndpointAndModelId() throws Exception {
        LlmConversation conv = new LlmConversation(
                "glm-5.1",
                Collections.singletonList(new LlmConversation.TurnMessage("user", "hello")),
                null);

        Request request = new OpenAiRequestBuilder().build(
                "https://opencode.ai/zen/go", "test-key", conv);

        assertEquals("https://opencode.ai/zen/go/v1/chat/completions",
                request.url().toString());
        assertEquals("Bearer test-key", request.header("Authorization"));

        Buffer body = new Buffer();
        request.body().writeTo(body);
        String json = body.readUtf8();
        org.json.JSONObject parsed = new org.json.JSONObject(json);
        assertEquals("glm-5.1", parsed.getString("model"));
        assertTrue(parsed.getBoolean("stream"));
        assertEquals("user", parsed.getJSONArray("messages")
                .getJSONObject(0)
                .getString("role"));
    }

    @Test
    public void build_sendsThinkingEffortForReasoningModels() throws Exception {
        LlmConversation conv = new LlmConversation(
                "deepseek-v4-pro",
                Collections.singletonList(new LlmConversation.TurnMessage("user", "hello")),
                "medium");

        Request request = new OpenAiRequestBuilder().build(
                "https://opencode.ai/zen/go", "test-key", conv);

        Buffer body = new Buffer();
        request.body().writeTo(body);
        org.json.JSONObject parsed = new org.json.JSONObject(body.readUtf8());
        assertEquals("medium", parsed.getString("reasoning_effort"));
        assertEquals("enabled", parsed.getJSONObject("thinking").getString("type"));
    }

    @Test
    public void parseEvent_ignoresJsonNullDeltas() {
        String event = "{\"choices\":[{\"delta\":{\"content\":null,"
                + "\"reasoning_content\":null},\"finish_reason\":null}]}";
        CapturingHandler handler = new CapturingHandler();

        boolean done = new OpenAiRequestBuilder().parseEvent(event, handler);

        assertFalse(done);
        assertEquals("", handler.content);
        assertEquals("", handler.reasoning);
    }

    @Test
    public void parseEvent_keepsReasoningAndContentSeparate() {
        CapturingHandler handler = new CapturingHandler();

        new OpenAiRequestBuilder().parseEvent(
                "{\"choices\":[{\"delta\":{\"reasoning_content\":\"想一下\"}}]}",
                handler);
        new OpenAiRequestBuilder().parseEvent(
                "{\"choices\":[{\"delta\":{\"content\":\"答案\"}}]}",
                handler);

        assertEquals("答案", handler.content);
        assertEquals("想一下", handler.reasoning);
    }
}
