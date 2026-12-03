package com.example.taskmanagement.validation;

/**
 * 「どの項目が、どのエラーか」を表す 1 件分のエラー。
 *
 * <p>record は、値を持つだけの小さな入れ物を、短く書ける Java の仕組み。
 * 例: new FieldError("title", ValidationErrorCode.TITLE_REQUIRED)
 *
 * @param field 項目名(JSON の項目名と同じ。"title"、"category"、"memo"、"dueDate")
 * @param code  エラーコード
 */
public record FieldError(String field, ValidationErrorCode code) {
}
