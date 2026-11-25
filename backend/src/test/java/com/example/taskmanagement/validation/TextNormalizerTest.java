package com.example.taskmanagement.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** TextNormalizer の単体テスト(DB・Spring は使わない)。 */
class TextNormalizerTest {

    /** docs/tech-stack.md 10.6 章の「空白」の一覧(Unicode の White_Space)。 */
    private static Set<Integer> documentedWhiteSpace() {
        Set<Integer> set = new HashSet<>();
        for (int cp = 0x0009; cp <= 0x000D; cp++) set.add(cp);
        set.add(0x0020);
        set.add(0x0085);
        set.add(0x00A0);
        set.add(0x1680);
        for (int cp = 0x2000; cp <= 0x200A; cp++) set.add(cp);
        set.add(0x2028);
        set.add(0x2029);
        set.add(0x202F);
        set.add(0x205F);
        set.add(0x3000);
        return set;
    }

    @Test
    @DisplayName("isWhiteSpace は、全コードポイントで、docs の一覧と完全に一致する")
    void whiteSpaceMatchesDocumentedSetForAllCodePoints() {
        Set<Integer> expected = documentedWhiteSpace();
        for (int cp = 0; cp <= Character.MAX_CODE_POINT; cp++) {
            assertEquals(expected.contains(cp), TextNormalizer.isWhiteSpace(cp),
                    "U+" + Integer.toHexString(cp).toUpperCase());
        }
    }

    @Test
    @DisplayName("stripWhiteSpace: 前後の半角・全角スペース・NBSP・TAB を除き、途中は残す")
    void strip() {
        assertEquals("請求書", TextNormalizer.stripWhiteSpace("　請求書　"));
        assertEquals("abc", TextNormalizer.stripWhiteSpace("  abc  "));
        assertEquals("abc", TextNormalizer.stripWhiteSpace(" abc "));
        assertEquals("abc", TextNormalizer.stripWhiteSpace("\t abc \t"));
        assertEquals("あ　い", TextNormalizer.stripWhiteSpace("　あ　い　"));
        assertEquals("a  b", TextNormalizer.stripWhiteSpace(" a  b "));
        assertEquals("", TextNormalizer.stripWhiteSpace("  　 \t"));
        assertEquals("", TextNormalizer.stripWhiteSpace(""));
        assertEquals("abc", TextNormalizer.stripWhiteSpace("abc"));
    }

    @Test
    @DisplayName("stripWhiteSpace: 絵文字(2 つの char でできた文字)を壊さない")
    void stripKeepsEmoji() {
        assertEquals("👍", TextNormalizer.stripWhiteSpace(" 👍 "));
        assertEquals("👍a", TextNormalizer.stripWhiteSpace("　👍a　"));
    }

    @Test
    @DisplayName("stripWhiteSpace: ゼロ幅文字は、除去しない")
    void stripKeepsZeroWidth() {
        assertEquals("​abc", TextNormalizer.stripWhiteSpace(" ​abc "));
        assertEquals("​", TextNormalizer.stripWhiteSpace(" ​ "));
    }

    @Test
    @DisplayName("containsLineBreak: LF・CR・CRLF・VT・FF・NEL・LS・PS を、改行として検出する")
    void containsLineBreak() {
        String[] withBreak = {"a\nb", "a\rb", "a\r\nb", "a\u000Bb", "a\u000Cb", "a\u0085b", "a b", "a b",
                "abc\n", "\nabc"};
        for (String text : withBreak) {
            assertTrue(TextNormalizer.containsLineBreak(text), "検出されるべき: " + escape(text));
        }
        String[] withoutBreak = {"", "abc", "a b", "a\tb", "あ　い", "a b"};
        for (String text : withoutBreak) {
            assertFalse(TextNormalizer.containsLineBreak(text), "検出されてはいけない: " + escape(text));
        }
    }

    @Test
    @DisplayName("unifyLineBreaks: すべての改行を LF に統一し、CRLF は 1 つの LF にする")
    void unifyLineBreaks() {
        assertEquals("a\nb", TextNormalizer.unifyLineBreaks("a\r\nb"));
        assertEquals("a\nb", TextNormalizer.unifyLineBreaks("a\rb"));
        assertEquals("a\nb", TextNormalizer.unifyLineBreaks("a\nb"));
        assertEquals("a\nb", TextNormalizer.unifyLineBreaks("a\u000Bb"));
        assertEquals("a\nb", TextNormalizer.unifyLineBreaks("a\u000Cb"));
        assertEquals("a\nb", TextNormalizer.unifyLineBreaks("a\u0085b"));
        assertEquals("a\nb", TextNormalizer.unifyLineBreaks("a b"));
        assertEquals("a\nb", TextNormalizer.unifyLineBreaks("a b"));
        assertEquals("a\n\nb", TextNormalizer.unifyLineBreaks("a\r\n\r\nb"));
        assertEquals("a\n\nb", TextNormalizer.unifyLineBreaks("a\n\rb")); // LF と CR は、別々の 2 つの改行
        assertEquals("abc", TextNormalizer.unifyLineBreaks("abc"));
        assertEquals("👍\n👍", TextNormalizer.unifyLineBreaks("👍\r\n👍"));
    }

    @Test
    @DisplayName("isEffectivelyEmpty: 空・空白だけ・ゼロ幅だけは「実質空」")
    void effectivelyEmpty() {
        String[] empty = {"", " ", "　　", " \t", "​", "﻿", "‌‍⁠", " ​　"};
        for (String text : empty) {
            assertTrue(TextNormalizer.isEffectivelyEmpty(text), "実質空のはず: " + escape(text));
        }
        String[] notEmpty = {"a", " a ", "​a", "👍", "\u0000", "・"};
        for (String text : notEmpty) {
            assertFalse(TextNormalizer.isEffectivelyEmpty(text), "実質空ではないはず: " + escape(text));
        }
    }

    @Test
    @DisplayName("codePointLength: 絵文字は 1 文字。String.length() とは、違う数になる")
    void codePointLength() {
        assertEquals(0, TextNormalizer.codePointLength(""));
        assertEquals(3, TextNormalizer.codePointLength("あいう"));
        assertEquals(1, TextNormalizer.codePointLength("👍"));
        assertEquals(2, "👍".length()); // String.length() は、char の数(2)になる
        assertEquals(100, TextNormalizer.codePointLength("👍".repeat(100)));
        assertEquals(200, ("👍".repeat(100)).length());
        // 結合した絵文字(ZWJ でつないだ家族)は、複数のコードポイントとして数える(確定仕様で許容)
        assertEquals(5, TextNormalizer.codePointLength("👨‍👩‍👧"));
    }

    @Test
    @DisplayName("hasInvalidCharacter: 制御文字・不正なサロゲートを検出する(TAB と LF は、メモだけ許可)")
    void invalidCharacters() {
        // NUL は、PostgreSQL が保存できないため、必ず拒否
        assertTrue(TextNormalizer.hasInvalidCharacter("a\u0000b", false));
        assertTrue(TextNormalizer.hasInvalidCharacter("a\u0000b", true));
        // その他の制御文字(C0、DEL、C1)
        assertTrue(TextNormalizer.hasInvalidCharacter("a\u0001b", true));
        assertTrue(TextNormalizer.hasInvalidCharacter("a\u007Fb", true));
        assertTrue(TextNormalizer.hasInvalidCharacter("a\u0090b", true));
        // 対になっていないサロゲート(不正な Unicode)
        assertTrue(TextNormalizer.hasInvalidCharacter("a\uD800b", false));
        assertTrue(TextNormalizer.hasInvalidCharacter("a\uDC00b", true));
        assertTrue(TextNormalizer.hasInvalidCharacter("\uD83D", true)); // 絵文字の前半だけ
        // TAB と LF
        assertTrue(TextNormalizer.hasInvalidCharacter("a\tb", false));
        assertFalse(TextNormalizer.hasInvalidCharacter("a\tb", true));
        assertTrue(TextNormalizer.hasInvalidCharacter("a\nb", false));
        assertFalse(TextNormalizer.hasInvalidCharacter("a\nb", true));
        // 正常な文字(絵文字は、対になっているので OK)
        assertFalse(TextNormalizer.hasInvalidCharacter("請求書 👍 abc", false));
        assertFalse(TextNormalizer.hasInvalidCharacter("", false));
    }

    /** 失敗時に、見えない文字が読めるように、エスケープして表示する。 */
    private static String escape(String text) {
        StringBuilder sb = new StringBuilder();
        text.codePoints().forEach(cp -> {
            if (cp < 0x20 || cp > 0x7E) {
                sb.append(String.format("\\u{%X}", cp));
            } else {
                sb.appendCodePoint(cp);
            }
        });
        return sb.toString();
    }
}
