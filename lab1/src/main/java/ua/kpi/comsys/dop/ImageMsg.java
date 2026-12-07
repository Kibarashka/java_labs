package ua.kpi.comsys.dop;

/**
 * Image notification.
 *
 * @param sender message author, must not be null or blank
 * @param url    image location, must not be null or blank
 * @param sizeKb image size in kilobytes, must be greater than 0
 */
public record ImageMsg(String sender, String url, int sizeKb) implements Notification {

    public ImageMsg {
        Validation.requireNotBlank(sender, "sender");
        Validation.requireNotBlank(url, "url");
        Validation.requirePositive(sizeKb, "sizeKb");
    }
}
