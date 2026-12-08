package com.shopassist.rag.vector;

public final class VectorMath {

    private VectorMath() {
    }

    /**
     * Cosine similarity is the comparison HNSWLib is configured to use in the lecture.
     * 1 means the same direction, 0 means unrelated.
     */
    public static double cosine(float[] left, float[] right) {
        if (left.length != right.length) {
            throw new IllegalArgumentException("Vectors must have the same length.");
        }
        double dot = 0.0;
        double leftSquare = 0.0;
        double rightSquare = 0.0;
        for (int i = 0; i < left.length; i++) {
            dot += left[i] * right[i];
            leftSquare += left[i] * left[i];
            rightSquare += right[i] * right[i];
        }
        if (leftSquare == 0.0 || rightSquare == 0.0) {
            return 0.0;
        }
        return dot / (Math.sqrt(leftSquare) * Math.sqrt(rightSquare));
    }
}
