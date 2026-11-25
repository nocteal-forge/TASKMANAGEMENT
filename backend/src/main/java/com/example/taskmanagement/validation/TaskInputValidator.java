package com.example.taskmanagement.validation;

import com.example.taskmanagement.dto.CreateTaskRequest;
import com.example.taskmanagement.entity.TaskCategory;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * タスク登録の入力を、検証し、保存してよい形に整える。
 *
 * <p>規則は、docs/tech-stack.md 10.6 章と、docs/database-design.md 6 章(確定仕様)のとおり。
 * 検証は、この 1 か所に集める(更新の API でも、同じ規則を使うため)。
 * DB には触れない。エラーは、見つかった分を、すべて集めて、まとめて知らせる。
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
     * 登録の入力を検証する。
     *
     * @param request 画面から来た入力(各項目は、null もありうる)
     * @return 検証に成功したときは、整えた結果
     * @throws ValidationException 1 つでも不正があるとき。見つかったエラーを、すべて持つ
     */
    public ValidatedTask validateForCreate(CreateTaskRequest request) {
        Objects.requireNonNull(request, "request");
        List<FieldError> errors = new ArrayList<>();

        String title = validateTitle(request.title(), errors);
        TaskCategory category = validateCategory(request.category(), errors);
        String memo = validateMemo(request.memo(), errors);
        LocalDate dueDate = validateDueDate(request.dueDate(), errors);

        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        return new ValidatedTask(title, category, memo, dueDate);
    }

    /** タイトル: 必須。改行は不可。前後の空白は除去。実質空は不可。不正な文字は不可。100 コードポイントまで。 */
    private String validateTitle(String rawTitle, List<FieldError> errors) {
        if (rawTitle == null) {
            errors.add(new FieldError("title", ValidationErrorCode.TITLE_REQUIRED));
            return null;
        }
        // 1. 改行系の文字は、前後も含めて、除去する「前」に拒否する
        if (TextNormalizer.containsLineBreak(rawTitle)) {
            errors.add(new FieldError("title", ValidationErrorCode.TITLE_CONTAINS_NEWLINE));
            return null;
        }
        // 2. 前後の空白を除去する
        String title = TextNormalizer.stripWhiteSpace(rawTitle);
        // 3. 空、または見た目が空(ゼロ幅文字だけ)なら、必須エラー
        if (TextNormalizer.isEffectivelyEmpty(title)) {
            errors.add(new FieldError("title", ValidationErrorCode.TITLE_REQUIRED));
            return null;
        }
        // 4. 保存できない文字(制御文字、対になっていないサロゲート)
        if (TextNormalizer.hasInvalidCharacter(title, false)) {
            errors.add(new FieldError("title", ValidationErrorCode.TITLE_INVALID_CHARACTER));
            return null;
        }
        // 5. 文字数(コードポイント)。除去した後の値を数える
        if (TextNormalizer.codePointLength(title) > TITLE_MAX_CODE_POINTS) {
            errors.add(new FieldError("title", ValidationErrorCode.TITLE_TOO_LONG));
            return null;
        }
        return title;
    }

    /** 分類: 必須。"today" / "tomorrow" / "this_week" / "completed" のどれか(大文字小文字を区別)。 */
    private TaskCategory validateCategory(String rawCategory, List<FieldError> errors) {
        if (rawCategory == null) {
            errors.add(new FieldError("category", ValidationErrorCode.CATEGORY_REQUIRED));
            return null;
        }
        Optional<TaskCategory> category = TaskCategory.fromValue(rawCategory);
        if (category.isEmpty()) {
            errors.add(new FieldError("category", ValidationErrorCode.CATEGORY_INVALID));
            return null;
        }
        return category.get();
    }

    /** メモ: 任意。改行は LF に統一。前後の空白は除去。実質空は null。1,000 コードポイントまで。 */
    private String validateMemo(String rawMemo, List<FieldError> errors) {
        if (rawMemo == null) {
            return null;
        }
        // 1. 改行を LF に統一する(CRLF は 1 つの LF)。文字数は、この後の値で数える
        String memo = TextNormalizer.unifyLineBreaks(rawMemo);
        // 2. 前後の空白(前後の改行を含む)を除去する
        memo = TextNormalizer.stripWhiteSpace(memo);
        // 3. 空、または見た目が空なら、「データなし」(null)として扱う
        if (TextNormalizer.isEffectivelyEmpty(memo)) {
            return null;
        }
        // 4. 保存できない文字(TAB と LF は許可)
        if (TextNormalizer.hasInvalidCharacter(memo, true)) {
            errors.add(new FieldError("memo", ValidationErrorCode.MEMO_INVALID_CHARACTER));
            return null;
        }
        // 5. 文字数(コードポイント。LF は 1 つ)
        if (TextNormalizer.codePointLength(memo) > MEMO_MAX_CODE_POINTS) {
            errors.add(new FieldError("memo", ValidationErrorCode.MEMO_TOO_LONG));
            return null;
        }
        return memo;
    }

    /**
     * 期限日: 任意。"yyyy-MM-dd" の形式で、存在する日付。年は 0001〜9999。
     * 省略と null は「なし」。空文字は不可。
     */
    private LocalDate validateDueDate(String rawDueDate, List<FieldError> errors) {
        if (rawDueDate == null) {
            return null;
        }
        // 1. 形式(4 桁-2 桁-2 桁。半角の数字だけ)。前後の空白は、除去しない
        if (!DATE_FORMAT.matcher(rawDueDate).matches()) {
            errors.add(new FieldError("dueDate", ValidationErrorCode.DUE_DATE_INVALID));
            return null;
        }
        // 2. 存在する日付か(厳密な暦の検証。2026-02-30 や 2027-02-29 は失敗する)
        try {
            LocalDate dueDate = LocalDate.parse(rawDueDate);
            // 3. 年の範囲。形式で 4 桁に限っているので、上限は 9999。下限は、0000 年を除く
            if (dueDate.getYear() < 1) {
                errors.add(new FieldError("dueDate", ValidationErrorCode.DUE_DATE_INVALID));
                return null;
            }
            return dueDate;
        } catch (DateTimeParseException e) {
            errors.add(new FieldError("dueDate", ValidationErrorCode.DUE_DATE_INVALID));
            return null;
        }
    }
}
