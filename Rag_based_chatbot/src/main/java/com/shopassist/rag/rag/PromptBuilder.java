package com.shopassist.rag.rag;

import com.shopassist.rag.vector.ScoredDocument;

import java.util.List;

/**
 * The lecture system prompt. Retrieved product documents are stuffed into
 * {context}, separated by a blank line, then sent as the system message.
 * The shopper's question is the human message.
 */
public final class PromptBuilder {

    private static final String PREFIX =
            "You are a helpful and knowledgeable shopping assistant for our e-commerce store.\n"
                    + "Use the following pieces of retrieved context to answer the question.\n"
                    + "If the answer is not in the context, say that you don't know or don't have information on that product.\n"
                    + "Use the product names, prices, and descriptions exactly as they appear in the documentation. Keep the answer concise.\n"
                    + "\n"
                    + "Context: ";

    private PromptBuilder() {
    }

    public static String systemPrompt(List<ScoredDocument> hits) {
        StringBuilder context = new StringBuilder();
        for (int i = 0; i < hits.size(); i++) {
            if (i > 0) {
                context.append("\n\n");
            }
            context.append(hits.get(i).getDocument().getPageContent());
        }
        return PREFIX + context.toString();
    }
}
