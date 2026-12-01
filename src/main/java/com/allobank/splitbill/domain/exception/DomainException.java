/** Purpose: Domain exception & error codes | Caller: Domain/Application/API | Deps: None | Public API: DomainException, ErrorCode | Side Effects: None. */
package com.allobank.splitbill.domain.exception;

public class DomainException extends RuntimeException {

    public enum ErrorCode {
        VALIDATION_ERROR(400),
        INVALID_SPLIT(400),
        INVALID_CALLBACK_URL(400),
        UNAUTHORIZED(401),
        FORBIDDEN(403),
        NOT_FOUND(404),
        CONFLICT(409),
        IDEMPOTENCY_CONFLICT(422),
        OVERPAYMENT(422);

        private final int httpStatus;

        ErrorCode(int httpStatus) {
            this.httpStatus = httpStatus;
        }

        public int httpStatus() {
            return httpStatus;
        }
    }

    private final ErrorCode errorCode;

    public DomainException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public ErrorCode errorCode() {
        return errorCode;
    }
}
