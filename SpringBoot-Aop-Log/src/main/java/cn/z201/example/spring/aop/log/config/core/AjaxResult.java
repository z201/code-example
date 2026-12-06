package cn.z201.example.spring.aop.log.config.core;

import java.io.Serializable;

/**
 * 返回结果
 *
 * @author z201.coding@gmail.com
 */
public class AjaxResult<T> implements Serializable {

    static final long serialVersionUID = 3320624190109556619L;

    private Boolean success;

    private Integer code;

    private String message;

    private T data;

    public Boolean getSuccess() {
        return success;
    }

    public void setSuccess(Boolean success) {
        this.success = success;
    }

    public Integer getCode() {
        return code;
    }

    public void setCode(Integer code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }

    private AjaxResult() {
    }

    public static <T> AjaxResult<T> success() {
        AjaxResult<T> result = new AjaxResult<>();
        result.setSuccess(Boolean.TRUE);
        result.setCode(SysConstant.ResultCode.SUCCESS);
        result.setMessage(null);
        return result;
    }

    /**
     * 重载歧义警告：此方法和 {@link #success(Object)} (泛型版) 都是单参数，
     * 当参数传 String 时 Java 编译器优先选择更具体的此版本（success(String msg)），
     * 而非泛型 success(T data)。因此 success("msg") 设置的是 message 字段，data 为 null。
     * 如果需要设置 data 字段，请使用非 String 类型参数，或调用 {@link #success(Object)}。
     */
    public static <T> AjaxResult<T> success(String msg) {
        AjaxResult<T> result = new AjaxResult<>();
        result.setSuccess(Boolean.TRUE);
        result.setCode(SysConstant.ResultCode.SUCCESS);
        result.setMessage(msg);
        return result;
    }

    public static <T> AjaxResult<T> success(Integer status, String msg) {
        AjaxResult<T> result = new AjaxResult<>();
        result.setSuccess(Boolean.TRUE);
        result.setCode(status);
        result.setMessage(msg);
        return result;
    }

    public static <T> AjaxResult<T> success(T data) {
        AjaxResult<T> result = new AjaxResult<>();
        result.setSuccess(Boolean.TRUE);
        result.setCode(SysConstant.ResultCode.SUCCESS);
        result.setMessage(null);
        result.setData(data);
        return result;
    }

    public static <T> AjaxResult<T> success(String msg, T data) {
        AjaxResult<T> result = new AjaxResult<>();
        result.setSuccess(Boolean.TRUE);
        result.setCode(SysConstant.ResultCode.SUCCESS);
        result.setMessage(msg);
        result.setData(data);
        return result;
    }

    public static <T> AjaxResult<T> failure(String msg) {
        AjaxResult<T> result = new AjaxResult<>();
        result.setSuccess(Boolean.FALSE);
        result.setCode(SysConstant.ResultCode.FAILURE);
        result.setMessage(msg);
        return result;
    }

    public static <T> AjaxResult<T> failure(Integer code, String msg) {
        AjaxResult<T> result = new AjaxResult<>();
        result.setSuccess(Boolean.FALSE);
        result.setCode(code);
        result.setMessage(msg);
        return result;
    }

}
