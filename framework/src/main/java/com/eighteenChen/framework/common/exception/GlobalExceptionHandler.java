package com.eighteenChen.framework.common.exception;

import cn.hutool.core.exceptions.StatefulException;
import com.baomidou.mybatisplus.core.exceptions.MybatisPlusException;
import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import lombok.extern.slf4j.Slf4j;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.response.Result;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.sql.SQLException;
import java.util.Map;
import java.util.stream.Collectors;

@ControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    GlobalExceptionHandler() {
        log.info("全局异常拦截器加载");
    }

    // ==================== 自定义业务异常（统一处理） ====================

    @ExceptionHandler({
            ServiceException.class,
            UserException.class,
            BusinessException.class,
            NotFoundException.class,
            UnauthorizedException.class,
            ForbiddenException.class,
            ValidationException.class,
            ExternalServiceException.class,
            RateLimitException.class
    })
    @ResponseBody
    public Result handleBizException(Exception e) {
        if (e instanceof UserException ue) {
            log.warn("[UserException] code={}, msg={}", ue.getCode(), ue.getMessage());
            return Result.error(ue.getCode(), ue.getMessage(), ue.getData());
        }
        int code;
        String msg;
        if (e instanceof ServiceException se)      { code = se.getCode(); msg = se.getMessage(); }
        else if (e instanceof BusinessException be) { code = be.getCode(); msg = be.getMessage(); }
        else if (e instanceof NotFoundException ne)  { code = ne.getCode(); msg = ne.getMessage(); }
        else if (e instanceof UnauthorizedException ue) { code = ue.getCode(); msg = ue.getMessage(); }
        else if (e instanceof ForbiddenException fe) { code = fe.getCode(); msg = fe.getMessage(); }
        else if (e instanceof ValidationException ve) { code = ve.getCode(); msg = ve.getMessage(); }
        else if (e instanceof ExternalServiceException ee) { code = ee.getCode(); msg = ee.getMessage(); }
        else if (e instanceof RateLimitException re) { code = re.getCode(); msg = re.getMessage(); }
        else { code = Constants.CODE_500; msg = e.getMessage(); }
        log.warn("[BizException] code={}, msg={}", code, msg);
        return Result.error(code, msg);
    }

    // ==================== 参数校验 ====================

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseBody
    public Result handleNotValid(MethodArgumentNotValidException e) {
        String msg = e.getBindingResult().getFieldErrors().stream()
                .map(this::describeFieldError).collect(Collectors.joining("; "));
        log.warn("[NotValid] {}", msg);
        return Result.error(Constants.CODE_400, msg);
    }

    @ExceptionHandler(BindException.class)
    @ResponseBody
    public Result handleBind(BindException e) {
        String msg = e.getFieldErrors().stream()
                .map(this::describeFieldError).collect(Collectors.joining("; "));
        log.warn("[Bind] {}", msg);
        return Result.error(Constants.CODE_400, msg);
    }

    /**
     * 字段校验消息直出会被 Spring 的类型转换英文原文泄漏到前端，这里统一改写为可读中文。
     */
    private String describeFieldError(FieldError error) {
        String message = error.getDefaultMessage();
        String code = error.getCode();
        if ("typeMismatch".equals(code) || (message != null && message.contains("Failed to convert property value"))) {
            return "参数格式不正确：" + error.getField();
        }
        return message == null || message.isBlank() ? "参数不正确：" + error.getField() : message;
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    @ResponseBody
    public Result handleMissingParam(MissingServletRequestParameterException e) {
        String p = e.getParameterName();
        log.warn("[MissingParam] {}", p);
        return Result.error(Constants.CODE_400, "缺少参数: " + p);
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    @ResponseBody
    public Result handleMissingHeader(MissingRequestHeaderException e) {
        String h = e.getHeaderName();
        log.warn("[MissingHeader] {}", h);
        return Result.error(Constants.CODE_400, "缺少请求头: " + h);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseBody
    public Result handleArgTypeMismatch(MethodArgumentTypeMismatchException e) {
        String t = e.getRequiredType() != null ? e.getRequiredType().getSimpleName() : "未知";
        log.warn("[ArgTypeMismatch] {} -> {}", e.getName(), t);
        return Result.error(Constants.CODE_400, "参数类型错误");
    }

    @ExceptionHandler(TypeMismatchException.class)
    @ResponseBody
    public Result handleTypeMismatch(TypeMismatchException e) {
        String t = e.getRequiredType() != null ? e.getRequiredType().getSimpleName() : "未知";
        log.warn("[TypeMismatch] {} -> {}", e.getPropertyName(), t);
        return Result.error(Constants.CODE_400, "参数类型错误");
    }

    // ==================== 请求格式 ====================

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseBody
    public Result handleHttpMsg(HttpMessageNotReadableException e) {
        String msg = "请求体格式错误";
        Throwable c = e.getCause();
        if (c instanceof JsonParseException)        msg = "JSON格式错误";
        else if (c instanceof InvalidFormatException) msg = "字段值格式错误";
        else if (e.getMessage() != null && e.getMessage().contains("Required request body is missing")) msg = "请求体不能为空";
        log.warn("[HttpMsg] {}", msg);
        return Result.error(Constants.CODE_400, msg);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    @ResponseBody
    public Result handleMethod(HttpRequestMethodNotSupportedException e) {
        log.warn("[MethodNotSupported] {}", e.getMethod());
        return Result.error(Constants.CODE_400, "不支持的请求方法");
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    @ResponseBody
    public Result handleMediaType(HttpMediaTypeNotSupportedException e) {
        log.warn("[MediaTypeNotSupported] {}", e.getContentType());
        return Result.error(Constants.CODE_400, "不支持的请求格式");
    }

    // ==================== 文件上传 ====================

    /**
     * 缺少 multipart part（例如上传接口没带文件）时 Spring 抛 MissingServletRequestPartException，
     * 之前未被映射会落到 catch-all 返回 500，前端只看到“系统内部错误”。
     */
    @ExceptionHandler(MissingServletRequestPartException.class)
    @ResponseBody
    public Result handleMissingPart(MissingServletRequestPartException e) {
        String part = e.getRequestPartName();
        log.warn("[MissingPart] {}", part);
        if ("file".equals(part) || "files".equals(part)) {
            return Result.error(Constants.CODE_400, "请选择要上传的文件");
        }
        return Result.error(Constants.CODE_400, "缺少上传内容: " + part);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    @ResponseBody
    public Result handleUploadSize(MaxUploadSizeExceededException e) {
        log.warn("[UploadSizeExceeded] {}", e.getMessage());
        return Result.error(Constants.CODE_400, "上传文件过大，请压缩后重试");
    }

    /**
     * 请求不是 multipart（Content-Type 不对）或 multipart 解析失败。
     */
    @ExceptionHandler(MultipartException.class)
    @ResponseBody
    public Result handleMultipart(MultipartException e) {
        log.warn("[Multipart] {}", e.getMessage());
        String m = e.getMessage() == null ? "" : e.getMessage();
        if (m.contains("not a multipart request")) {
            return Result.error(Constants.CODE_400, "请使用 multipart/form-data 上传文件");
        }
        return Result.error(Constants.CODE_400, "文件上传解析失败，请重试");
    }

    // ==================== 404 ====================

    @ExceptionHandler(NoResourceFoundException.class)
    @ResponseBody
    public Result handleNoResource(NoResourceFoundException e) {
        log.warn("[NoResource] {}", e.getResourcePath());
        return Result.error(Constants.CODE_404, "请求地址不存在");
    }

    @ExceptionHandler(NoHandlerFoundException.class)
    @ResponseBody
    public Result handleNoHandler(NoHandlerFoundException e) {
        log.warn("[NoHandler] {}", e.getRequestURL());
        return Result.error(Constants.CODE_404, "请求地址不存在");
    }

    // ==================== 数据库 ====================

    @ExceptionHandler(DuplicateKeyException.class)
    @ResponseBody
    public Result handleDuplicate(DuplicateKeyException e) {
        log.warn("[DuplicateKey] {}", e.getMessage());
        return Result.error(Constants.CODE_400, "数据已存在，请勿重复提交");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseBody
    public Result handleDataIntegrity(DataIntegrityViolationException e) {
        log.warn("[DataIntegrity] {}", e.getMessage());
        return Result.error(Constants.CODE_400, "数据操作失败");
    }

    @ExceptionHandler(SQLException.class)
    @ResponseBody
    public Result handleSql(SQLException e) {
        log.error("[SQL] {}", e.getMessage(), e);
        return Result.error(Constants.CODE_500, "数据库操作失败");
    }

    @ExceptionHandler(MybatisPlusException.class)
    @ResponseBody
    public Result handleMybatis(MybatisPlusException e) {
        log.error("[Mybatis] {}", e.getMessage(), e);
        if (e.getMessage() != null && e.getMessage().contains("optimistic")) {
            return Result.error(Constants.CODE_400, "数据已被其他人修改，请刷新后重试");
        }
        return Result.error(Constants.CODE_500, "数据操作失败");
    }

    // ==================== 权限 ====================

    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    @ResponseBody
    public Result handleAccessDenied(Exception e) {
        log.warn("[AccessDenied] {}", e.getMessage());
        return Result.error(Constants.CODE_403, "没有操作权限");
    }

    @ExceptionHandler(org.springframework.security.authorization.AuthorizationDeniedException.class)
    @ResponseBody
    public Result handleAuthDenied(Exception e) {
        log.warn("[AuthDenied] {}", e.getMessage());
        return Result.error(Constants.CODE_403, "没有操作权限");
    }

    @ExceptionHandler(org.springframework.security.core.AuthenticationException.class)
    @ResponseBody
    public Result handleAuth(Exception e) {
        log.warn("[Auth] {}", e.getMessage());
        return Result.error(Constants.CODE_401, "未登录或登录已过期");
    }

    // ==================== 其他 ====================

    @ExceptionHandler(StatefulException.class)
    @ResponseBody
    public Result handleStateful(StatefulException e) {
        log.warn("[Stateful] {}", e.getMessage());
        return Result.error(Constants.CODE_500, e.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseBody
    public Result handleIllegal(IllegalArgumentException e) {
        log.warn("[Illegal] {}", e.getMessage());
        return Result.error(Constants.CODE_400, e.getMessage());
    }

    @ExceptionHandler(NullPointerException.class)
    @ResponseBody
    public Result handleNpe(NullPointerException e) {
        log.error("[NPE] {}", e.getMessage(), e);
        return Result.error(Constants.CODE_500, "系统处理异常");
    }

    @ExceptionHandler(Exception.class)
    @ResponseBody
    public Result handleAll(Exception e) {
        log.error("[Exception] {}", e.getMessage(), e);
        return Result.error(Constants.CODE_500, "系统内部错误");
    }
}
