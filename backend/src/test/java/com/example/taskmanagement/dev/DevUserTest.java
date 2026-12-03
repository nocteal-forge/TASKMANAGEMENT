package com.example.taskmanagement.dev;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Profile;

/** 暫定ユーザーまわりの単体テスト。DB・Spring は使わない(DB を使う確認は、工程 3-B と工程 5)。 */
class DevUserTest {

    @Test
    @DisplayName("login_id は、開発用と分かる名前で、users.login_id の上限(50 文字)に収まる")
    void loginId() {
        assertEquals("dev-local-user", DevUserInitializer.LOGIN_ID);
        assertTrue(DevUserInitializer.LOGIN_ID.length() <= 50);
    }

    @Test
    @DisplayName("password_hash は、ハッシュの形式ではない「ログイン不可の印」(! で始まる)で、列の上限(255)に収まる")
    void passwordHashIsLockedMarker() {
        String hash = DevUserInitializer.LOCKED_PASSWORD_HASH;
        assertTrue(hash.startsWith("!"));
        assertTrue(hash.length() <= 255);
        // 代表的なパスワードハッシュの形式(bcrypt・argon2・scrypt・PBKDF2・{id} 形式)のどれにも、一致しない
        assertFalse(hash.matches("^\\$2[abxy]?\\$.*"));
        assertFalse(hash.startsWith("$argon2"));
        assertFalse(hash.startsWith("$scrypt"));
        assertFalse(hash.startsWith("$pbkdf2"));
        assertFalse(hash.matches("^\\{[a-zA-Z0-9]+}.*"));
    }

    @Test
    @DisplayName("暫定の部品は、すべて @Profile(\"dev\") だけで有効になる(dev 以外では、存在しない)")
    void devComponentsAreDevProfileOnly() {
        for (Class<?> type : new Class<?>[] {DevUserInitializer.class, DevCurrentUserProvider.class,
                LocalAccessGuardFilter.class}) {
            Profile profile = type.getAnnotation(Profile.class);
            assertNotNull(profile, type.getSimpleName() + " に @Profile がない");
            assertArrayEquals(new String[] {"dev"}, profile.value(), type.getSimpleName());
        }
    }

    @Test
    @DisplayName("初期化の前に、暫定ユーザーの id を求めると、例外(黙って null を返さない)")
    void userIdBeforeInitializationFails() {
        DevUserInitializer initializer = new DevUserInitializer(null);
        assertThrows(IllegalStateException.class, initializer::userId);
        assertThrows(IllegalStateException.class, () -> new DevCurrentUserProvider(initializer).currentUserId());
    }
}
