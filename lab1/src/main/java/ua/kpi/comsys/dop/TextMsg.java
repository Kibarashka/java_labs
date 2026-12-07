package ua.kpi.comsys.dop;

/**
 * Plain text notification.
 *
 * @param sender message author, must not be null or blank
 * @param text   message body, must not be null or blank
 */
public record TextMsg(String sender, String text) implements Notification {

    public TextMsg {
        Validation.requireNotBlank(sender, "sender");
        Validation.requireNotBlank(text, "text");
    }
}
