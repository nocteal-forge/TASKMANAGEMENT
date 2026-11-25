package com.example.taskmanagement;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// 一時的に保留。このテストは、環境変数の設定によっては、開発用 DB に接続しうる。
// 使い捨てのテスト用 DB(Testcontainers)を使う形に置き換えるまで、実行しない(docs/tech-stack.md 10.10 章)。
@Disabled("テスト基盤の整備まで保留(開発用 DB への接続を防ぐ)")
@SpringBootTest
class TaskmanagementApplicationTests {

	@Test
	void contextLoads() {
	}

}
