package com.example.taskmanagement.web;

import com.example.taskmanagement.dto.ErrorResponse;
import com.example.taskmanagement.service.TaskNotFoundException;
import com.example.taskmanagement.validation.ValidationException;
import org.hibernate.exception.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 例外を、決まった形のエラー JSON(ErrorResponse)と、HTTP ステータスに変換する「エラー係」。
 *
 * <p>@RestControllerAdvice は、「すべての Controller で起きた例外を、ここで受け止める」という印。
 * 返事の message には、入力内容を含めない。想定外のエラーの詳細は、返事に出さず、ログにだけ残す。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** position の複合ユニーク制約の名前(schema.sql)。 */
    static final String POSITION_CONSTRAINT = "tasks_user_category_position_key";

    /** 入力検証エラー → 400。見つかったエラーを、すべて返す。 */
    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<ErrorResponse> handleValidation(ValidationException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse("VALIDATION_ERROR", "invalid input", e.getErrors()));
    }

    /** JSON が壊れている、本文がない、未知の項目がある、型が違う → 400。 */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleNotReadable(HttpMessageNotReadableException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ErrorResponse.of("INVALID_REQUEST", "malformed request body"));
    }

    /** URL の id が、数値でない、または 1 未満 → 400。 */
    @ExceptionHandler({InvalidIdException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ErrorResponse> handleInvalidId(Exception e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ErrorResponse.of("INVALID_ID", "invalid id"));
    }

    /** タスクが見つからない(他の利用者のタスクを含む)→ 404。 */
    @ExceptionHandler({TaskNotFoundException.class, NoResourceFoundException.class})
    public ResponseEntity<ErrorResponse> handleNotFound(Exception e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ErrorResponse.of("NOT_FOUND", "not found"));
    }

    /** Content-Type が JSON でない → 415。 */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleUnsupportedMediaType(HttpMediaTypeNotSupportedException e) {
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                .body(ErrorResponse.of("UNSUPPORTED_MEDIA_TYPE", "content type must be application/json"));
    }

    /** そのメソッドは、使えない(例: 登録の URL に GET)→ 405。 */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotAllowed(HttpRequestMethodNotSupportedException e) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .body(ErrorResponse.of("METHOD_NOT_ALLOWED", "method not allowed"));
    }

    /**
     * DB の制約違反。position の複合ユニーク制約の違反だけを、制約の名前で識別して 409 にする。
     * (他の制約違反を、position の競合と、取り違えないため)。それ以外は、想定外として 500。
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrity(DataIntegrityViolationException e) {
        if (isPositionConflict(e)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ErrorResponse.of("POSITION_CONFLICT", "position conflict"));
        }
        log.error("unexpected data integrity violation", e);
        return internalError();
    }

    /** 想定外のエラー → 500。詳細は、返事に出さず、ログにだけ残す。 */
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(RuntimeException e) {
        log.error("unexpected error", e);
        return internalError();
    }

    private static ResponseEntity<ErrorResponse> internalError() {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ErrorResponse.of("INTERNAL_ERROR", "internal error"));
    }

    /** 原因をたどり、「一意制約違反(23505)で、制約名が position のもの」があるか調べる。 */
    static boolean isPositionConflict(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof ConstraintViolationException cve
                    && "23505".equals(cve.getSQLState())
                    && POSITION_CONSTRAINT.equals(cve.getConstraintName())) {
                return true;
            }
        }
        return false;
    }
}
