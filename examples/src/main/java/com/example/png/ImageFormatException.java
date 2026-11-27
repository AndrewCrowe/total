package com.example.png;

/** A checked exception for Java callers that prefer exceptions to {@code Result}. */
public class ImageFormatException extends Exception {
    private static final long serialVersionUID = 1L;

    public ImageFormatException(String message) {
        super(message);
    }
}
