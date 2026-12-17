package com.stretchx.app;

public class StretchCalculator {

    public static int[] calculate(
            int screenHeight,
            int numerator,
            int denominator
    ) {
        if (screenHeight < 200 || screenHeight > 10000) {
            throw new IllegalArgumentException(
                    "Tinggi layar tidak valid"
            );
        }

        if (numerator <= 0 || denominator <= 0) {
            throw new IllegalArgumentException(
                    "Rasio tidak valid"
            );
        }

        int width = Math.round(
                (float) screenHeight
                        * numerator / denominator
        );

        if (width < 200 || width > 10000) {
            throw new IllegalArgumentException(
                    "Lebar layar tidak valid"
            );
        }

        return new int[]{width, screenHeight};
    }
}
