package com.example.taskmanagement.web;

/** URL の id が、正の整数でないことを知らせる例外(400 INVALID_ID)。 */
public class InvalidIdException extends RuntimeException {

    public InvalidIdException() {
        super("invalid id");
    }
}
