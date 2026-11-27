package com.example.taskmanagement.auth;

/**
 * 「いま操作している利用者は誰か」を答える部品の、約束事(インターフェース)。
 *
 * <p>Service は、この部品だけに、利用者を尋ねる。実装は、環境ごとに違う:
 * 開発環境では、暫定ユーザー(dev パッケージ)。正式な認証の実装後は、ログイン中の利用者。
 * このインターフェース自体は、認証の実装後も、残る。
 */
public interface CurrentUserProvider {

    /** いまの利用者の id(users.id)。 */
    Long currentUserId();
}
