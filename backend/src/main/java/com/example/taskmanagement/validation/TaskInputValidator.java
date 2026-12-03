package com.example.taskmanagement.validation;

import com.example.taskmanagement.dto.CreateTaskRequest;
import com.example.taskmanagement.entity.TaskCategory;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * タスク登録の入力を、検証し、保存してよい形に整える(簡素版)。
 *
 * <p>検証は、この 1 か所に集める(更新の API でも、同じ規則を使うため)。DB には触れない。
 * エラーは、見つかった分を、すべて集めて、まとめて知らせる。
 *
 * <p>整える内容は、前後の空白の除去(Java 標準の strip)だけ。
 * 検証に成功すると、整えた値を入れた CreateTaskRequest を、新しく作って返す。
 *
 * <p>@Component は、「Spring が、このクラスのインスタンスを 1 つ作って、必要な所に渡す」という印。
 * テストでは、普通に new で作れる。
 */
@Component
public class TaskInputValidator {

    static final int TITLE_MAX_CODE_POINTS = 100;
    static final int MEMO_MAX_CODE_POINTS = 1000;

    /** 期限日の形式。\d は半角の数字だけ(全角の数字は不可)。 */
    private static final Pattern DATE_FORMAT = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");

    /**
     * 登録の入力を検証し、整えた入力を返す。
     *
     * @param request 画面から来た入力(各項目は、null もありうる)
     * @return 前後の空白を除いた入力。メモが空なら null
     * @throws ValidationException 1 つでも不正があるとき。見つかったエラーを、すべて持つ
     */
    public CreateTaskRequest validateForCreate(CreateTaskRequest request) {
        Objects.requireNonNull(request, "request");
        List<FieldError> errors = new ArrayList<>();

        String title = validateTitle(request.title(), errors);
        String category = validateCategory(request.category(), errors);
        String memo = validateMemo(request.memo(), errors);
        String dueDate = validateDueDate(request.dueDate(), errors);

        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        return new CreateTaskRequest(title, category, memo, dueDate);
    }

    /** タイトル: 必須。前後の空白は除去。空は不可。NUL 文字は不可。100 コードポイントまで。 */
    private String validateTitle(String rawTitle, List<FieldError> errors) {
        if (rawTitle == null) {
            errors.add(new FieldError("title", ValidationErrorCode.TITLE_REQUIRED));
            return null;
        }
        String title = rawTitle.strip();
        if (title.isEmpty()) {
            errors.add(new FieldError("title", ValidationErrorCode.TITLE_REQUIRED));
            return null;
        }
        if (containsNul(title)) {
            errors.add(new FieldError("title", ValidationErrorCode.TITLE_INVALID_CHARACTER));
            return null;
        }
        if (codePointLength(title) > TITLE_MAX_CODE_POINTS) {
            errors.add(new FieldError("title", ValidationErrorCode.TITLE_TOO_LONG));
            return null;
        }
        return title;
    }

    /** 分類: 必須。"today" / "tomorrow" / "this_week" / "completed" のどれか(大文字小文字を区別)。 */
    private String validateCategory(String rawCategory, List<FieldError> errors) {
        if (rawCategory == null) {
            errors.add(new FieldError("category", ValidationErrorCode.CATEGORY_REQUIRED));
            return null;
        }
        if (TaskCategory.fromValue(rawCategory).isEmpty()) {
            errors.add(new FieldError("category", ValidationErrorCode.CATEGORY_INVALID));
            return null;
        }
        return rawCategory;
    }

    /** メモ: 任意。前後の空白は除去。空は null(データなし)。NUL 文字は不可。1,000 コードポイントまで。 */
    private String validateMemo(String rawMemo, List<FieldError> errors) {
        if (rawMemo == null) {
            return null;
        }
        String memo = rawMemo.strip();
        if (memo.isEmpty()) {
            return null;
        }
        if (containsNul(memo)) {
            errors.add(new FieldError("memo", ValidationErrorCode.MEMO_INVALID_CHARACTER));
            return null;
        }
        if (codePointLength(memo) > MEMO_MAX_CODE_POINTS) {
            errors.add(new FieldError("memo", ValidationErrorCode.MEMO_TOO_LONG));
            return null;
        }
        return memo;
    }

    /**
     * 期限日: 任意。"yyyy-MM-dd" の形式で、存在する日付。年は 0001〜9999。
     * 省略と null は「なし」。空文字は不可。
     */
    private String validateDueDate(String rawDueDate, List<FieldError> errors) {
        if (rawDueDate == null) {
            return null;
        }
        // 1. 形式(4 桁-2 桁-2 桁。半角の数字だけ)。前後の空白は、除去しない
        if (!DATE_FORMAT.matcher(rawDueDate).matches()) {
            errors.add(new FieldError("dueDate", ValidationErrorCode.DUE_DATE_INVALID));
            return null;
        }
        // 2. 存在する日付か(厳密な暦の検証。2026-02-30 や 2027-02-29 は失敗する)。年は 1 以上
        try {
            LocalDate dueDate = LocalDate.parse(rawDueDate);
            if (dueDate.getYear() < 1) {
                errors.add(new FieldError("dueDate", ValidationErrorCode.DUE_DATE_INVALID));
                return null;
            }
            return rawDueDate;
        } catch (DateTimeParseException e) {
            errors.add(new FieldError("dueDate", ValidationErrorCode.DUE_DATE_INVALID));
            return null;
        }
    }

    /** NUL 文字(コード 0)を含むか。PostgreSQL は、NUL を保存できず、エラー(500)になるため、先に断る。 */
    private static boolean containsNul(String text) {
        return text.indexOf('\u0000') >= 0;
    }

    /** 文字数を、コードポイント(絵文字なども 1 文字)で数える。 */
    private static int codePointLength(String text) {
        return text.codePointCount(0, text.length());
    }
}
