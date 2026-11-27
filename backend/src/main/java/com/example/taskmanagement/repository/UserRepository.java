package com.example.taskmanagement.repository;

import com.example.taskmanagement.entity.User;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/** users テーブルの Repository(Spring Data JPA)。DB に対する処理を、メソッドごとに定義する。 */
public interface UserRepository extends JpaRepository<User, Long> {

    /** login_id で 1 件探す(SELECT)。 */
    Optional<User> findByLoginId(String loginId);

    /**
     * id で 1 件探し、その行を「ロック」する(SELECT ... FOR UPDATE)。
     * ロックされた行は、トランザクションが終わる(コミットまたはロールバック)まで、
     * 他のトランザクションが、同じようにロックしようとすると、順番を待たされる。
     * 同じ利用者のタスク登録を、1 件ずつ順番に処理するために使う(position の重複を防ぐ)。
     * ロックは、トランザクションの中でしか、使えない(呼び出し側が @Transactional)。
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") Long id);

    /**
     * 暫定ユーザーを作る(開発環境のみ)。同じ login_id がすでにあれば、何もしない(ON CONFLICT DO NOTHING)。
     * 存在確認と作成を、1 つの SQL で行うため、複数回の起動や同時起動でも、重複しない。
     *
     * @return 作成した行数(すでにあれば 0)
     */
    @Modifying
    @Transactional
    @Query(value = "INSERT INTO users (login_id, password_hash) VALUES (:loginId, :passwordHash) "
            + "ON CONFLICT (login_id) DO NOTHING", nativeQuery = true)
    int insertIfAbsent(@Param("loginId") String loginId, @Param("passwordHash") String passwordHash);
}
