package com.shopassist.rag.vector;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VectorMathTest {

    @Test
    void cosineIsOneForTheSameDirectionAndZeroForOrthogonalVectors() {
        assertEquals(1.0, VectorMath.cosine(new float[]{1f, 0f}, new float[]{4f, 0f}), 0.000001);
        assertEquals(0.0, VectorMath.cosine(new float[]{1f, 0f}, new float[]{0f, 2f}), 0.000001);
        assertTrue(VectorMath.cosine(new float[]{1f, 1f}, new float[]{1f, 0f}) > 0.5);
    }
}
