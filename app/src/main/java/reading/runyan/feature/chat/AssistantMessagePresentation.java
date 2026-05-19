package reading.runyan.feature.chat;

final class AssistantMessagePresentation {

    private AssistantMessagePresentation() {}

    static boolean shouldShowReasoning(String reasoningMarkdown,
                                       String answerMarkdown) {
        return hasText(reasoningMarkdown) && !hasText(answerMarkdown);
    }

    static String cleanAnswerMarkdown(String answerMarkdown) {
        if (answerMarkdown == null) return "";
        String compact = answerMarkdown.replaceAll("\\s+", "");
        if (!compact.isEmpty() && compact.length() % 4 == 0) {
            boolean onlyNull = true;
            for (int i = 0; i < compact.length(); i += 4) {
                if (!"null".equals(compact.substring(i, i + 4))) {
                    onlyNull = false;
                    break;
                }
            }
            if (onlyNull) return "";
        }
        return answerMarkdown;
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
