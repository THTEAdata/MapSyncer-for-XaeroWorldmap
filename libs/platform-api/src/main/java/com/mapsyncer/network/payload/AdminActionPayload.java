package com.mapsyncer.network.payload;

/**
 * 客户端 -> 服务端的管理动作请求（仅 OP 可用）。
 *
 * @param action 动作 ID
 * @param arg    参数（维度 ID / 半径等，无参数时为空串）
 */
public record AdminActionPayload(String action, String arg) {

    public static final String ID = "admin_action";

    // 动作 ID
    public static final String GENERATE_ALL = "generate_all";
    public static final String FORCE_CURRENT = "force_current";
    public static final String SET_RADIUS = "set_radius";
    public static final String RELOAD_CONFIG = "reload_config";
    public static final String STATUS = "status";
    public static final String SELFTEST = "selftest";
    public static final String CANCEL = "cancel";
    public static final String CACHE_STATS = "cache_stats";
}
