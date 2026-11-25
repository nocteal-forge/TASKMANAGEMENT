package com.example.taskmanagement.validation;

import java.util.regex.Pattern;

/**
 * 文字列を「調べる」「整える」ための、小さな道具をまとめたクラス。
 *
 * <p>docs/tech-stack.md 10.6 章の「文字の定義」を、そのままコードにしたもの。
 * 状態を持たない道具だけなので、すべて static メソッド(インスタンスを作らずに呼べる)にしている。
 * 文字は、char(16 ビット)ではなく、Unicode のコードポイント(int)で扱う。
 * 絵文字「👍」は、char では 2 つ分だが、コードポイントでは 1 つ。
 */
public final class TextNormalizer {

    /** Unicode の White_Space プロパティを持つ文字(半角・全角スペース、NBSP、TAB、改行など)。 */
    private static final Pattern WHITE_SPACE = Pattern.compile("\\p{IsWhite_Space}");

    private TextNormalizer() {
        // 道具箱なので、インスタンスは作らない
    }

    /** 空白(前後から除去する文字)か。 */
    public static boolean isWhiteSpace(int codePoint) {
        return WHITE_SPACE.matcher(new String(Character.toChars(codePoint))).matches();
    }

    /** 改行系の文字か(LF、CR、VT、FF、NEL、LS、PS)。 */
    public static boolean isLineBreak(int codePoint) {
        return switch (codePoint) {
            case 0x000A, 0x000B, 0x000C, 0x000D, 0x0085, 0x2028, 0x2029 -> true;
            default -> false;
        };
    }

    /** ゼロ幅文字か(U+200B、200C、200D、2060、FEFF)。除去はしないが、「実質空」の判定に使う。 */
    public static boolean isZeroWidth(int codePoint) {
        return switch (codePoint) {
            case 0x200B, 0x200C, 0x200D, 0x2060, 0xFEFF -> true;
            default -> false;
        };
    }

    /** 改行系の文字が、1 つでも含まれるか。 */
    public static boolean containsLineBreak(String text) {
        return text.codePoints().anyMatch(TextNormalizer::isLineBreak);
    }

    /**
     * すべての改行系の文字を、LF(\n)に統一する。CRLF(\r\n)は、1 つの LF にする。
     *
     * <p>例: "a\r\nb" → "a\nb"、"a\rb" → "a\nb"、"a b" → "a\nb"
     */
    public static String unifyLineBreaks(String text) {
        StringBuilder result = new StringBuilder(text.length());
        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                result.append('\n'); // CRLF は 2 文字で 1 つの改行
                i += 2;
            } else if (isLineBreak(c)) {
                result.append('\n');
                i++;
            } else {
                result.append(c);
                i++;
            }
        }
        return result.toString();
    }

    /**
     * 前後の空白を除去する。途中の空白は、そのまま残す。
     *
     * <p>例: "　請求書　" → "請求書"、"あ　い" → "あ　い"(途中は残る)
     */
    public static String stripWhiteSpace(String text) {
        int start = 0;
        int end = text.length();
        // 先頭から、空白でない文字が見つかるまで、位置を進める
        while (start < end) {
            int codePoint = text.codePointAt(start);
            if (!isWhiteSpace(codePoint)) {
                break;
            }
            start += Character.charCount(codePoint);
        }
        // 末尾から、空白でない文字が見つかるまで、位置を戻す
        while (end > start) {
            int codePoint = text.codePointBefore(end);
            if (!isWhiteSpace(codePoint)) {
                break;
            }
            end -= Character.charCount(codePoint);
        }
        return text.substring(start, end);
    }

    /** 空白とゼロ幅文字だけで、できているか(空文字も含む)。見た目が「実質空」の判定に使う。 */
    public static boolean isEffectivelyEmpty(String text) {
        return text.codePoints().allMatch(cp -> isWhiteSpace(cp) || isZeroWidth(cp));
    }

    /** 文字数。Unicode のコードポイントで数える(String.length() は使わない)。 */
    public static int codePointLength(String text) {
        return text.codePointCount(0, text.length());
    }

    /**
     * 保存できない文字が、含まれるか。制御文字(U+0000〜001F、007F〜009F)と、
     * 対になっていないサロゲート(不正な Unicode)。
     *
     * @param allowTabAndLineFeed true なら、TAB と LF は、許可する(メモ用)。タイトルは false
     */
    public static boolean hasInvalidCharacter(String text, boolean allowTabAndLineFeed) {
        return text.codePoints().anyMatch(cp -> isInvalidCharacter(cp, allowTabAndLineFeed));
    }

    private static boolean isInvalidCharacter(int codePoint, boolean allowTabAndLineFeed) {
        if (codePoint >= 0xD800 && codePoint <= 0xDFFF) {
            return true; // 対になっていないサロゲート
        }
        boolean isControl = codePoint <= 0x001F || (codePoint >= 0x007F && codePoint <= 0x009F);
        if (!isControl) {
            return false;
        }
        boolean isAllowed = allowTabAndLineFeed && (codePoint == 0x0009 || codePoint == 0x000A);
        return !isAllowed;
    }
}
