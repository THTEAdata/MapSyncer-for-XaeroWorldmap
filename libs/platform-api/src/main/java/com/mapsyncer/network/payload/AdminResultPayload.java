package com.mapsyncer.network.payload;

/**
 * 服务端 -> 客户端的管理动作结果。
 *
 * @param action  对应请求的动作 ID
 * @param ok      是否成功
 * @param message 展示文本
 */
public record AdminResultPayload(String action, boolean ok, String message) {

    public static final String ID = "admin_result";
}
