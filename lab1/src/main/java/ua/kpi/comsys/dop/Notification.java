package ua.kpi.comsys.dop;

/**
 * Closed hierarchy of notification kinds.
 * Every implementation is an immutable record; processing logic lives in {@link NotificationProcessor}.
 */
public sealed interface Notification permits TextMsg, ImageMsg, AudioMsg {

    String sender();
}
