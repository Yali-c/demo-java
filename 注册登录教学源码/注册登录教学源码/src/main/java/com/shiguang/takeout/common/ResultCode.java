package com.shiguang.takeout.common;

/**
 * 统一响应状态码枚举
 *
 * 全项目只认这三个状态码，不再在代码里写魔法数字：
 *   SUCCESS(200)      操作成功
 *   ERROR(400)        业务失败 / 参数校验不通过（账号密码错、验证码错、账号禁用……），msg 里放给用户看的原因
 *   UNAUTHORIZED(4001) 未登录 / 登录已失效，前端据此跳回登录页
 *
 * 为什么用枚举？
 *   状态码集中定义在一处，改名、加码只改这里；Controller / Service / 拦截器
 *   都引用枚举常量，避免各处手写 200、400、4001 出现拼写不一致。
 */
public enum ResultCode {

    /** 操作成功 */
    SUCCESS(200, "操作成功"),

    /** 业务失败 / 参数错误 */
    ERROR(400, "操作失败"),

    /** 未登录 / 登录已失效 */
    UNAUTHORIZED(4001, "登录已失效，请重新登录");

    /** 状态码 */
    private final Integer code;

    /** 提示信息 */
    private final String msg;

    ResultCode(Integer code, String msg) {
        this.code = code;
        this.msg = msg;
    }

    public Integer getCode() {
        return code;
    }

    public String getMsg() {
        return msg;
    }
}
