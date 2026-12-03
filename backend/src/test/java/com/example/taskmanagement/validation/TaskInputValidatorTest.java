package com.example.taskmanagement.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.taskmanagement.dto.CreateTaskRequest;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** TaskInputValidator(簡素版)の単体テスト(DB・Spring は使わない)。 */
class TaskInputValidatorTest {

    private final TaskInputValidator validator = new TaskInputValidator();

    // ---- 補助メソッド ----

    private CreateTaskRequest ok(String title, String category, String memo, String dueDate) {
        return validator.validateForCreate(new CreateTaskRequest(title, category, memo, dueDate));
    }

    private List<FieldError> errors(String title, String category, String memo, String dueDate) {
        ValidationException e = assertThrows(ValidationException.class,
                () -> validator.validateForCreate(new CreateTaskRequest(title, category, memo, dueDate)));
        return e.getErrors();
    }

    private void assertTitleError(ValidationErrorCode expected, String title) {
        assertEquals(List.of(new FieldError("title", expected)), errors(title, "today", null, null),
                "タイトル: " + title.replace("\n", "\\n").replace("\r", "\\r"));
    }

    // ---- タイトル ----

    @Test
    @DisplayName("V-01 正常なタイトル。前後の半角・全角スペース・TAB は、除去して保存する(NBSP は除去しない)")
    void titleNormal() {
        CreateTaskRequest r = ok("　請求書を確認する ", "today", null, null);
        assertEquals("請求書を確認する", r.title());
        assertEquals("today", r.category());
        assertNull(r.memo());
        assertNull(r.dueDate());
        assertEquals("abc", ok("\tabc\t", "today", null, null).title());
        // strip() は、ノーブレークスペース(U+00A0)を、空白として扱わない(簡素化による仕様の変更点)
        assertEquals("\u00A0abc\u00A0", ok("\u00A0abc\u00A0", "today", null, null).title());
    }

    @Test
    @DisplayName("V-02 タイトル未入力(null・空文字)は、TITLE_REQUIRED")
    void titleRequired() {
        assertEquals(List.of(new FieldError("title", ValidationErrorCode.TITLE_REQUIRED)),
                errors(null, "today", null, null));
        assertTitleError(ValidationErrorCode.TITLE_REQUIRED, "");
    }

    @Test
    @DisplayName("V-03 空白だけのタイトルは、TITLE_REQUIRED")
    void titleOnlyWhiteSpace() {
        for (String title : new String[] {" ", "  ", "　　", "\t", "\u2003\u3000", " \n "}) {
            assertTitleError(ValidationErrorCode.TITLE_REQUIRED, title);
        }
    }

    @Test
    @DisplayName("V-05 タイトル 100 コードポイントは OK、V-06 101 は TITLE_TOO_LONG(境界値)")
    void titleLengthBoundary() {
        assertEquals(100, ok("あ".repeat(100), "today", null, null).title().codePointCount(0, 100));
        assertTitleError(ValidationErrorCode.TITLE_TOO_LONG, "あ".repeat(101));
        assertEquals("あ".repeat(99), ok("あ".repeat(99), "today", null, null).title());
    }

    @Test
    @DisplayName("V-07 前後の空白は、除去してから数える(空白 + 100 文字 + 空白 は OK)")
    void titleLengthAfterStrip() {
        String title = "　" + "あ".repeat(100) + " ";
        assertEquals("あ".repeat(100), ok(title, "today", null, null).title());
        // 空白を除いても 101 なら、エラー
        assertTitleError(ValidationErrorCode.TITLE_TOO_LONG, "　" + "あ".repeat(101) + "　");
    }

    @Test
    @DisplayName("V-08 絵文字は、コードポイントで数える(👍×100 は OK、×101 は TITLE_TOO_LONG)")
    void titleEmoji() {
        assertEquals("👍".repeat(100), ok("👍".repeat(100), "today", null, null).title());
        assertTitleError(ValidationErrorCode.TITLE_TOO_LONG, "👍".repeat(101));
        // 結合した絵文字(ZWJ 家族)は 5 コードポイント。20 個で 100 は OK、21 個で 105 は NG
        ok("👨\u200D👩\u200D👧".repeat(20), "today", null, null);
        assertTitleError(ValidationErrorCode.TITLE_TOO_LONG, "👨\u200D👩\u200D👧".repeat(21));
    }

    @Test
    @DisplayName("V-09 タイトルの前後の改行は除去、途中の改行は、そのまま保存(簡素化による仕様の変更点)")
    void titleNewline() {
        assertEquals("abc", ok("abc\n", "today", null, null).title());
        assertEquals("abc", ok("\r\nabc", "today", null, null).title());
        assertEquals("a\nb", ok("a\nb", "today", null, null).title());
    }

    @Test
    @DisplayName("V-11 NUL 文字(コード 0)を含むタイトルは、TITLE_INVALID_CHARACTER")
    void titleNul() {
        for (String title : new String[] {"a\u0000b", "\u0000", "abc\u0000"}) {
            assertTitleError(ValidationErrorCode.TITLE_INVALID_CHARACTER, title);
        }
    }

    @Test
    @DisplayName("V-12 途中の空白(全角・半角)は、そのまま保持する")
    void titleKeepsInnerWhiteSpace() {
        assertEquals("あ　い", ok("あ　い", "today", null, null).title());
        assertEquals("a  b", ok(" a  b ", "today", null, null).title());
    }

    // ---- メモ ----

    @Test
    @DisplayName("V-13 メモ未入力(null)は null。V-14 空・空白・改行だけのメモも null(データなし)")
    void memoEmpty() {
        assertNull(ok("x", "today", null, null).memo());
        for (String memo : new String[] {"", " ", "　", "  \n　", "\r\n\r\n", "\t\n\t"}) {
            assertNull(ok("x", "today", memo, null).memo(), "null になるはず: [" + memo + "]");
        }
    }

    @Test
    @DisplayName("V-15 メモ 1,000 コードポイントは OK、1,001 は MEMO_TOO_LONG(境界値)")
    void memoLengthBoundary() {
        assertEquals("あ".repeat(1000), ok("x", "today", "あ".repeat(1000), null).memo());
        assertEquals(List.of(new FieldError("memo", ValidationErrorCode.MEMO_TOO_LONG)),
                errors("x", "today", "あ".repeat(1001), null));
        assertEquals("👍".repeat(1000), ok("x", "today", "👍".repeat(1000), null).memo());
        assertEquals(List.of(new FieldError("memo", ValidationErrorCode.MEMO_TOO_LONG)),
                errors("x", "today", "👍".repeat(1001), null));
    }

    @Test
    @DisplayName("V-16 メモの前後の空白・改行は除去。途中の CRLF は、そのまま(統一しない)。CRLF は 2 文字と数える")
    void memoLineBreaks() {
        assertEquals("a\r\nb", ok("x", "today", "a\r\nb", null).memo());
        assertEquals("a\r\nb", ok("x", "today", "\r\na\r\nb\r\n", null).memo());
        // CRLF は 2 コードポイント。1,000 ちょうどは OK、1,001 は NG(簡素化による仕様の変更点)
        String exact = "あ".repeat(498) + "\r\n" + "い".repeat(500);
        assertEquals(1000, exact.codePointCount(0, exact.length()));
        assertEquals(exact, ok("x", "today", exact, null).memo());
        String over = "あ".repeat(499) + "\r\n" + "い".repeat(500);
        assertEquals(List.of(new FieldError("memo", ValidationErrorCode.MEMO_TOO_LONG)),
                errors("x", "today", over, null));
    }

    @Test
    @DisplayName("V-16b メモの TAB と LF は許可。途中の空白は、そのまま保持")
    void memoAllowsTabAndKeepsInnerWhiteSpace() {
        assertEquals("a\tb", ok("x", "today", "a\tb", null).memo());
        assertEquals("a  　b", ok("x", "today", " a  　b ", null).memo());
    }

    @Test
    @DisplayName("V-17 NUL 文字を含むメモは、MEMO_INVALID_CHARACTER")
    void memoNul() {
        for (String memo : new String[] {"a\u0000b", "\u0000"}) {
            assertEquals(List.of(new FieldError("memo", ValidationErrorCode.MEMO_INVALID_CHARACTER)),
                    errors("x", "today", memo, null));
        }
    }

    // ---- 期限日 ----

    @Test
    @DisplayName("V-18 正常な期限日(うるう年・年の範囲の両端・過去の日付を含む)")
    void dueDateValid() {
        assertEquals("2026-12-01", ok("x", "today", null, "2026-12-01").dueDate());
        assertEquals("2028-02-29", ok("x", "today", null, "2028-02-29").dueDate());
        assertEquals("0001-01-01", ok("x", "today", null, "0001-01-01").dueDate());
        assertEquals("9999-12-31", ok("x", "today", null, "9999-12-31").dueDate());
        assertEquals("1999-01-01", ok("x", "today", null, "1999-01-01").dueDate());
    }

    @Test
    @DisplayName("V-19 存在しない日付・形式違い・年の範囲外は、DUE_DATE_INVALID")
    void dueDateInvalid() {
        String[] invalid = {"2026-02-30", "2027-02-29", "2026-13-01", "2026-00-10", "2026-04-31", "2026-12-32",
                "2026-1-1", "20261201", "2026/12/01", "2026-12-01T00:00:00", "2026-12-01 ", " 2026-12-01",
                "", " ", "abc", "２０２６-12-01", "+2026-12-01", "0000-01-01", "0000-12-31", "10000-01-01",
                "-0001-01-01", "2026-12-01\n"};
        for (String dueDate : invalid) {
            assertEquals(List.of(new FieldError("dueDate", ValidationErrorCode.DUE_DATE_INVALID)),
                    errors("x", "today", null, dueDate), "期限日: [" + dueDate + "]");
        }
    }

    @Test
    @DisplayName("V-20 期限日の省略・null は「なし」")
    void dueDateNone() {
        assertNull(ok("x", "today", null, null).dueDate());
    }

    // ---- 分類 ----

    @Test
    @DisplayName("V-21 4 つの分類は、すべて OK(完了への直接登録も、可)")
    void categoryValid() {
        for (String category : new String[] {"today", "tomorrow", "this_week", "completed"}) {
            assertEquals(category, ok("x", category, null, null).category());
        }
    }

    @Test
    @DisplayName("V-22 不正な分類は CATEGORY_INVALID、省略・null は CATEGORY_REQUIRED")
    void categoryInvalid() {
        for (String category : new String[] {"Today", "TODAY", "今日", "", " today", "done", "todo", "this-week"}) {
            assertEquals(List.of(new FieldError("category", ValidationErrorCode.CATEGORY_INVALID)),
                    errors("x", category, null, null), "分類: [" + category + "]");
        }
        assertEquals(List.of(new FieldError("category", ValidationErrorCode.CATEGORY_REQUIRED)),
                errors("x", null, null, null));
    }

    // ---- 複数のエラー ----

    @Test
    @DisplayName("V-23 複数の項目が不正なときは、すべてのエラーを、項目の順に返す")
    void multipleErrors() {
        assertEquals(
                List.of(new FieldError("title", ValidationErrorCode.TITLE_REQUIRED),
                        new FieldError("category", ValidationErrorCode.CATEGORY_INVALID),
                        new FieldError("memo", ValidationErrorCode.MEMO_INVALID_CHARACTER),
                        new FieldError("dueDate", ValidationErrorCode.DUE_DATE_INVALID)),
                errors("  ", "Today", "a\u0000b", "2026-02-30"));
        assertEquals(
                List.of(new FieldError("title", ValidationErrorCode.TITLE_TOO_LONG),
                        new FieldError("category", ValidationErrorCode.CATEGORY_REQUIRED)),
                errors("あ".repeat(101), null, null, null));
    }

    @Test
    @DisplayName("エラーの内容(ValidationException のメッセージ)に、入力内容を含めない")
    void exceptionMessageDoesNotContainInput() {
        ValidationException e = assertThrows(ValidationException.class,
                () -> validator.validateForCreate(new CreateTaskRequest("秘密のタイトル", "秘密の分類", null, null)));
        assertEquals("invalid input", e.getMessage());
    }

    @Test
    @DisplayName("エラーの一覧は、後から書き換えられない")
    void errorsAreImmutable() {
        List<FieldError> list = errors("  ", "today", null, null);
        assertThrows(UnsupportedOperationException.class, () -> list.add(null));
    }

    @Test
    @DisplayName("request 自体が null のときは、NullPointerException(呼び出し側の誤り)")
    void nullRequest() {
        assertThrows(NullPointerException.class, () -> validator.validateForCreate(null));
    }
}
