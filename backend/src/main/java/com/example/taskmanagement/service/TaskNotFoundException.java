package com.example.taskmanagement.service;

/** 指定したタスクが、見つからないことを知らせる例外(他の利用者のタスクも、同じ扱い)。 */
public class TaskNotFoundException extends RuntimeException {

    public TaskNotFoundException() {
        super("task not found");
    }
}
