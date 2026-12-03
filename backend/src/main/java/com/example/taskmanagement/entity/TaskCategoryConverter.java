package com.example.taskmanagement.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * DB の文字列("today" など)と、Java の TaskCategory を、相互に変換する「通訳」。
 *
 * <p>Task の category 項目に @Convert で指定している。保存するときは TaskCategory → 文字列、
 * 読み込むときは 文字列 → TaskCategory。DB の構造(varchar(20))は、変わらない。
 */
@Converter
public class TaskCategoryConverter implements AttributeConverter<TaskCategory, String> {

    /** Java → DB。TaskCategory.TODAY → "today"。 */
    @Override
    public String convertToDatabaseColumn(TaskCategory attribute) {
        return attribute == null ? null : attribute.value();
    }

    /** DB → Java。"today" → TaskCategory.TODAY。4 つ以外の値が DB にあれば、異常として、例外にする。 */
    @Override
    public TaskCategory convertToEntityAttribute(String dbData) {
        if (dbData == null) {
            return null;
        }
        return TaskCategory.fromValue(dbData)
                .orElseThrow(() -> new IllegalStateException("unknown category value in database"));
    }
}
