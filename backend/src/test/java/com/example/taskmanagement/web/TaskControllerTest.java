package com.example.taskmanagement.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.taskmanagement.auth.CurrentUserProvider;
import com.example.taskmanagement.dev.DevUserInitializer;
import com.example.taskmanagement.dev.LocalAccessGuardFilter;
import com.example.taskmanagement.dto.CreateTaskRequest;
import com.example.taskmanagement.dto.TaskResponse;
import com.example.taskmanagement.repository.TaskRepository;
import com.example.taskmanagement.repository.UserRepository;
import com.example.taskmanagement.service.TaskNotFoundException;
import com.example.taskmanagement.service.TaskService;
import com.example.taskmanagement.validation.TaskInputValidator;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * TaskController(受付窓口)と GlobalExceptionHandler(エラー係)の単体テスト。
 *
 * <p>@WebMvcTest は、Web の部分(Controller など)だけを、起動する。DB・Repository・暫定ユーザーの
 * 初期化は、動かない(最後のテストで、それを確認する)。TaskService は、偽物(モック)に差し替える。
 * 検証係(TaskInputValidator)は、本物を使う。
 */
@WebMvcTest(TaskController.class)
@Import({TaskInputValidator.class, JacksonStrictConfig.class})
class TaskControllerTest {

    private static final Instant CREATED = Instant.parse("2026-11-25T01:23:45.678901Z");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationContext context;

    @MockitoBean
    private TaskService taskService;

    private ResultActions postJson(String json) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.post("/api/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.getBytes(StandardCharsets.UTF_8)));
    }

    private static TaskResponse response(long id, String title, String memo, LocalDate dueDate, String category,
            int position) {
        return new TaskResponse(id, title, memo, dueDate, category, position, CREATED, CREATED);
    }

    // ---- 登録(正常) ----

    @Test
    @DisplayName("登録: 検証係が整えた値だけが Service に渡り、201・Location・返事の形が正しい")
    void createReturns201() throws Exception {
        when(taskService.create(any(CreateTaskRequest.class)))
                .thenReturn(response(1, "請求書を確認する", null, null, "today", 1));

        postJson("{\"title\":\"　請求書を確認する \",\"category\":\"today\"}")
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/tasks/1"))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("請求書を確認する"))
                .andExpect(jsonPath("$.memo").value((Object) null))
                .andExpect(jsonPath("$.dueDate").value((Object) null))
                .andExpect(jsonPath("$.category").value("today"))
                .andExpect(jsonPath("$.position").value(1))
                .andExpect(jsonPath("$.createdAt").value("2026-11-25T01:23:45.678901Z"))
                .andExpect(jsonPath("$.updatedAt").value("2026-11-25T01:23:45.678901Z"))
                .andExpect(jsonPath("$.userId").doesNotExist());

        ArgumentCaptor<CreateTaskRequest> captor = ArgumentCaptor.forClass(CreateTaskRequest.class);
        verify(taskService).create(captor.capture());
        assertEquals("請求書を確認する", captor.getValue().title()); // 前後の全角・半角スペースが除去されている
        assertEquals("today", captor.getValue().category());
        assertNull(captor.getValue().memo());
        assertNull(captor.getValue().dueDate());
    }

    @Test
    @DisplayName("登録: メモ・期限日つき。メモの前後の空白・改行は除去される(改行の統一は、しない)")
    void createWithMemoAndDueDate() throws Exception {
        when(taskService.create(any(CreateTaskRequest.class)))
                .thenReturn(response(2, "x", "a\nb", LocalDate.of(2028, 2, 29), "completed", 1));

        postJson("{\"title\":\"x\",\"category\":\"completed\",\"memo\":\"a\\r\\nb\\r\\n\",\"dueDate\":\"2028-02-29\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dueDate").value("2028-02-29"))
                .andExpect(jsonPath("$.category").value("completed"));

        ArgumentCaptor<CreateTaskRequest> captor = ArgumentCaptor.forClass(CreateTaskRequest.class);
        verify(taskService).create(captor.capture());
        assertEquals("a\r\nb", captor.getValue().memo()); // 前後の改行は除去。途中の CRLF は、そのまま
        assertEquals("2028-02-29", captor.getValue().dueDate());
        assertEquals("completed", captor.getValue().category());
    }

    @Test
    @DisplayName("登録: memo・dueDate が明示的な null でも、省略と同じ(201)")
    void createWithExplicitNulls() throws Exception {
        when(taskService.create(any(CreateTaskRequest.class)))
                .thenReturn(response(3, "x", null, null, "today", 1));

        postJson("{\"title\":\"x\",\"category\":\"today\",\"memo\":null,\"dueDate\":null}")
                .andExpect(status().isCreated());
    }

    // ---- 登録(検証エラー。Service は呼ばれない) ----

    @Test
    @DisplayName("登録: 検証エラーは 400。すべてのエラーを返し、Service は呼ばれない")
    void createValidationErrors() throws Exception {
        postJson("{\"title\":\"  \",\"category\":\"Today\",\"dueDate\":\"2026-02-30\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors.length()").value(3))
                .andExpect(jsonPath("$.errors[0].field").value("title"))
                .andExpect(jsonPath("$.errors[0].code").value("TITLE_REQUIRED"))
                .andExpect(jsonPath("$.errors[1].field").value("category"))
                .andExpect(jsonPath("$.errors[1].code").value("CATEGORY_INVALID"))
                .andExpect(jsonPath("$.errors[2].field").value("dueDate"))
                .andExpect(jsonPath("$.errors[2].code").value("DUE_DATE_INVALID"));
        verifyNoInteractions(taskService);
    }

    @Test
    @DisplayName("登録: NUL 文字(コード 0)を含むタイトル・メモは、400。Service は呼ばれない")
    void createRejectsNul() throws Exception {
        postJson("{\"title\":\"ab\\u0000\",\"category\":\"today\",\"memo\":\"x\\u0000y\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].code").value("TITLE_INVALID_CHARACTER"))
                .andExpect(jsonPath("$.errors[1].code").value("MEMO_INVALID_CHARACTER"));
        verifyNoInteractions(taskService);
    }

    @Test
    @DisplayName("登録: 空の JSON {} は、必須項目のエラー 2 件(400)")
    void createEmptyObject() throws Exception {
        postJson("{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].code").value("TITLE_REQUIRED"))
                .andExpect(jsonPath("$.errors[1].code").value("CATEGORY_REQUIRED"));
        verifyNoInteractions(taskService);
    }

    // ---- 登録(JSON の厳格さ。Jackson 3 の挙動の確認) ----

    @Test
    @DisplayName("登録: 未知の項目(userId・position・id など)は拒否(400 INVALID_REQUEST)。Service は呼ばれない")
    void createRejectsUnknownFields() throws Exception {
        String[] bodies = {
                "{\"title\":\"x\",\"category\":\"today\",\"userId\":99}",
                "{\"title\":\"x\",\"category\":\"today\",\"position\":5}",
                "{\"title\":\"x\",\"category\":\"today\",\"id\":1}",
                "{\"title\":\"x\",\"category\":\"today\",\"createdAt\":\"2026-01-01T00:00:00Z\"}",
                "{\"titel\":\"x\",\"category\":\"today\"}"
        };
        for (String body : bodies) {
            postJson(body)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        }
        verifyNoInteractions(taskService);
    }

    @Test
    @DisplayName("登録: 型が違う値(数値・真偽値・配列・オブジェクトの title など)は、400。文字列に変換されない")
    void createRejectsWrongTypes() throws Exception {
        String[] bodies = {
                "{\"title\":123,\"category\":\"today\"}",
                "{\"title\":true,\"category\":\"today\"}",
                "{\"title\":[\"a\"],\"category\":\"today\"}",
                "{\"title\":{\"x\":1},\"category\":\"today\"}",
                "{\"title\":\"x\",\"category\":1}",
                "{\"title\":\"x\",\"category\":\"today\",\"memo\":5}",
                "{\"title\":\"x\",\"category\":\"today\",\"dueDate\":20261201}"
        };
        for (String body : bodies) {
            int actual = postJson(body).andReturn().getResponse().getStatus();
            assertEquals(400, actual, "400 になるべき(本文): " + body);
        }
        verifyNoInteractions(taskService);
    }

    @Test
    @DisplayName("登録: 壊れた JSON・本文なし・null だけの本文は、400 INVALID_REQUEST")
    void createRejectsMalformedBodies() throws Exception {
        postJson("{").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        postJson("").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        postJson("null").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        mockMvc.perform(MockMvcRequestBuilders.post("/api/tasks").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        verifyNoInteractions(taskService);
    }

    @Test
    @DisplayName("登録: Content-Type が JSON でなければ 415")
    void createRejectsNonJson() throws Exception {
        mockMvc.perform(post("/api/tasks").contentType(MediaType.TEXT_PLAIN)
                        .content("{\"title\":\"x\",\"category\":\"today\"}"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
        verifyNoInteractions(taskService);
    }

    // ---- 詳細取得 ----

    @Test
    @DisplayName("詳細: 200 と、全項目(日付は 2026-12-01、日時は UTC の ISO 文字列)")
    void getReturns200() throws Exception {
        when(taskService.get(5L)).thenReturn(response(5, "歯医者", "メモ", LocalDate.of(2026, 12, 1), "this_week", 3));

        mockMvc.perform(get("/api/tasks/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.title").value("歯医者"))
                .andExpect(jsonPath("$.memo").value("メモ"))
                .andExpect(jsonPath("$.dueDate").value("2026-12-01"))
                .andExpect(jsonPath("$.category").value("this_week"))
                .andExpect(jsonPath("$.position").value(3))
                .andExpect(jsonPath("$.createdAt").value("2026-11-25T01:23:45.678901Z"));
    }

    @Test
    @DisplayName("詳細: 見つからない(他の利用者のタスクを含む)は 404 NOT_FOUND")
    void getNotFound() throws Exception {
        when(taskService.get(anyLong())).thenThrow(new TaskNotFoundException());

        mockMvc.perform(get("/api/tasks/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    @DisplayName("詳細: 正の整数でない id(abc・0・-1・1.5・桁あふれ)は 400 INVALID_ID。Service は呼ばれない")
    void getInvalidId() throws Exception {
        for (String id : new String[] {"abc", "0", "-1", "1.5", "99999999999999999999"}) {
            mockMvc.perform(get("/api/tasks/" + id))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_ID"));
        }
        verifyNoInteractions(taskService);
    }

    // ---- 一覧 ----

    @Test
    @DisplayName("一覧: 200 と、4 分類のキー・タスクの全項目(8 項目)。userId は出ない")
    void listReturns200WithAllFields() throws Exception {
        when(taskService.list()).thenReturn(Map.of(
                "today", List.of(response(1, "請求書", "A 社宛て", LocalDate.of(2026, 12, 5), "today", 1)),
                "tomorrow", List.of(),
                "this_week", List.of(),
                "completed", List.of()));

        mockMvc.perform(get("/api/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.today[0].id").value(1))
                .andExpect(jsonPath("$.today[0].title").value("請求書"))
                .andExpect(jsonPath("$.today[0].memo").value("A 社宛て"))
                .andExpect(jsonPath("$.today[0].dueDate").value("2026-12-05"))
                .andExpect(jsonPath("$.today[0].category").value("today"))
                .andExpect(jsonPath("$.today[0].position").value(1))
                .andExpect(jsonPath("$.today[0].createdAt").value("2026-11-25T01:23:45.678901Z"))
                .andExpect(jsonPath("$.today[0].updatedAt").value("2026-11-25T01:23:45.678901Z"))
                .andExpect(jsonPath("$.today[0].userId").doesNotExist())
                .andExpect(jsonPath("$.tomorrow").isEmpty())
                .andExpect(jsonPath("$.this_week").isEmpty())
                .andExpect(jsonPath("$.completed").isEmpty());
    }

    @Test
    @DisplayName("一覧: 全タスクが 0 件でも 200。4 分類とも空の配列")
    void listReturns200WhenNoTasks() throws Exception {
        when(taskService.list()).thenReturn(Map.of(
                "today", List.of(), "tomorrow", List.of(), "this_week", List.of(), "completed", List.of()));

        mockMvc.perform(get("/api/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.today").isArray())
                .andExpect(jsonPath("$.today").isEmpty())
                .andExpect(jsonPath("$.tomorrow").isEmpty())
                .andExpect(jsonPath("$.this_week").isEmpty())
                .andExpect(jsonPath("$.completed").isEmpty());
    }

    // ---- その他のエラー ----

    @Test
    @DisplayName("使えないメソッドは 405、存在しない URL は 404(どちらも、決まった JSON の形)")
    void methodNotAllowedAndUnknownPath() throws Exception {
        mockMvc.perform(put("/api/tasks/1"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
        mockMvc.perform(get("/api/unknown"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    @DisplayName("position の制約違反(制約名で識別)は 409 POSITION_CONFLICT。別の制約違反は 500")
    void conflictIsIdentifiedByConstraintName() throws Exception {
        when(taskService.create(any(CreateTaskRequest.class))).thenThrow(new DataIntegrityViolationException("dup",
                new ConstraintViolationException("dup", new SQLException("dup", "23505"),
                        "tasks_user_category_position_key")));
        postJson("{\"title\":\"x\",\"category\":\"today\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("POSITION_CONFLICT"));

        when(taskService.create(any(CreateTaskRequest.class))).thenThrow(new DataIntegrityViolationException("dup",
                new ConstraintViolationException("dup", new SQLException("dup", "23505"), "users_login_id_key")));
        postJson("{\"title\":\"x\",\"category\":\"today\"}")
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"));
    }

    @Test
    @DisplayName("想定外の例外は 500。詳細(例外のメッセージ)は、返事に含まれない")
    void unexpectedErrorHidesDetails() throws Exception {
        when(taskService.create(any(CreateTaskRequest.class))).thenThrow(new IllegalStateException("secret detail"));

        String body = postJson("{\"title\":\"x\",\"category\":\"today\"}")
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(body.contains("secret detail"));
    }

    // ---- 環境の分離(DB・暫定ユーザーが動かないこと) ----

    @Test
    @DisplayName("この試験では、DB・Repository・暫定ユーザーの初期化・門番は、存在しない(DB に接続しない)")
    void sliceHasNoDatabaseOrDevComponents() {
        Class<?>[] absent = {DataSource.class, EntityManagerFactory.class, UserRepository.class,
                TaskRepository.class, DevUserInitializer.class, CurrentUserProvider.class,
                LocalAccessGuardFilter.class};
        for (Class<?> type : absent) {
            assertTrue(context.getBeanNamesForType(type).length == 0, "存在してはいけない: " + type.getSimpleName());
        }
        // Service は、偽物(モック)に差し替わっている
        assertEquals(1, context.getBeanNamesForType(TaskService.class).length);
    }
}
