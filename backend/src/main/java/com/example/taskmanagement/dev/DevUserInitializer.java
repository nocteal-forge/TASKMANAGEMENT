package com.example.taskmanagement.dev;

import com.example.taskmanagement.entity.User;
import com.example.taskmanagement.repository.UserRepository;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * 【暫定・開発環境のみ】起動時に、開発用の暫定ユーザーを用意する。
 * 正式な認証の実装時に、この dev パッケージごと削除する(docs/tech-stack.md 10.5 章)。
 *
 * <p>@Profile("dev"): dev プロファイルを、明示的に指定したときだけ、このクラスが有効になる。
 * SmartInitializingSingleton: 「すべての部品の準備が済んだ直後(Web サーバーが依頼を受け付ける前)」に、
 * 1 度だけ呼ばれる。ここで例外が出ると、アプリは起動に失敗し、API は、使えない。
 */
@Component
@Profile("dev")
public class DevUserInitializer implements SmartInitializingSingleton {

    /** 暫定ユーザーの login_id。開発用と分かる名前。 */
    public static final String LOGIN_ID = "dev-local-user";

    /**
     * 暫定ユーザーの password_hash。ハッシュの形式ではない、ログイン不可の印。
     * 「!」で始まる値は、「ログインできないアカウント」を表す(Unix の慣習)。
     * 将来の認証の実装では、この印の利用者が、どんな入力でも、ログインできないことを、テストで確認する。
     */
    public static final String LOCKED_PASSWORD_HASH = "!DEV-ONLY-LOGIN-DISABLED";

    private final UserRepository userRepository;
    private volatile Long userId;

    public DevUserInitializer(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public void afterSingletonsInstantiated() {
        // 1. なければ作る(あれば何もしない)。存在確認と作成は、1 つの SQL で、不可分に行われる
        userRepository.insertIfAbsent(LOGIN_ID, LOCKED_PASSWORD_HASH);

        // 2. 同じ login_id の利用者を取り出す
        User user = userRepository.findByLoginId(LOGIN_ID)
                .orElseThrow(() -> new IllegalStateException("dev user could not be created"));

        // 3. 既存の同名ユーザーを、無条件に使わない。ログイン不可の印と一致しなければ、起動を失敗させる
        if (!LOCKED_PASSWORD_HASH.equals(user.getPasswordHash())) {
            throw new IllegalStateException(
                    "a user with login_id '" + LOGIN_ID + "' already exists and is not the locked dev user");
        }
        this.userId = user.getId();
    }

    /** 暫定ユーザーの id。初期化の前に呼ぶと、例外。 */
    public Long userId() {
        Long id = this.userId;
        if (id == null) {
            throw new IllegalStateException("dev user is not initialized");
        }
        return id;
    }
}
