package com.example.taskmanagement.web;

import com.example.taskmanagement.dto.CreateTaskRequest;
import com.example.taskmanagement.dto.TaskResponse;
import com.example.taskmanagement.service.TaskService;
import com.example.taskmanagement.validation.TaskInputValidator;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * タスクの API の「受付窓口」。HTTP の依頼を受け取り、結果を返す。業務の判断は、しない。
 *
 * <p>流れ: 依頼(JSON)→ 検証係(TaskInputValidator)→ 手続き係(TaskService)→ 返事。
 * エラーは、例外として投げ、GlobalExceptionHandler が、決まった形の JSON にする。
 */
@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    private final TaskInputValidator validator;
    private final TaskService taskService;

    public TaskController(TaskInputValidator validator, TaskService taskService) {
        this.validator = validator;
        this.taskService = taskService;
    }

    /**
     * タスク登録(POST /api/tasks)。
     * 検証に成功すると 201 Created。失敗すると、ValidationException(400)。
     */
    @PostMapping
    public ResponseEntity<TaskResponse> create(@RequestBody CreateTaskRequest request) {
        CreateTaskRequest validated = validator.validateForCreate(request); // 検証・整形(DB は使わない)
        TaskResponse response = taskService.create(validated);              // 整えた値を渡す
        return ResponseEntity
                .created(URI.create("/api/tasks/" + response.id()))     // Location ヘッダー
                .body(response);
    }

    /**
     * タスク一覧(GET /api/tasks)。現在の利用者のタスクを、4 分類にまとめて返す。
     * 0 件でも 200(4 分類とも空のリスト)。
     */
    @GetMapping
    public Map<String, List<TaskResponse>> list() {
        return taskService.list();
    }

    /**
     * タスク詳細(GET /api/tasks/{id})。
     * id が、正の整数でなければ 400、見つからなければ 404。
     */
    @GetMapping("/{id}")
    public TaskResponse get(@PathVariable Long id) {
        if (id < 1) {
            throw new InvalidIdException();
        }
        return taskService.get(id);
    }
}
