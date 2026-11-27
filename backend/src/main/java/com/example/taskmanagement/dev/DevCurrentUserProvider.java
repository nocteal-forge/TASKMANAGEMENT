package com.example.taskmanagement.dev;

import com.example.taskmanagement.auth.CurrentUserProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * 【暫定・開発環境のみ】「いまの利用者」として、暫定ユーザー(dev-local-user)を答える。
 * dev プロファイル以外では、この部品が存在しないため、アプリは起動しない(暫定が、黙って使われない)。
 * 正式な認証の実装時に、削除し、ログイン中の利用者を答える実装に置き換える。
 */
@Component
@Profile("dev")
public class DevCurrentUserProvider implements CurrentUserProvider {

    private final DevUserInitializer initializer;

    public DevCurrentUserProvider(DevUserInitializer initializer) {
        this.initializer = initializer;
    }

    @Override
    public Long currentUserId() {
        return initializer.userId();
    }
}
