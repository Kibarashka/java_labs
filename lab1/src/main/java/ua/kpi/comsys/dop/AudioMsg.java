package ua.kpi.comsys.dop;

/**
 * Audio notification.
 *
 * @param sender          message author, must not be null or blank
 * @param durationSeconds audio length in seconds, must be greater than 0
 */
public record AudioMsg(String sender, int durationSeconds) implements Notification {

    public AudioMsg {
        Validation.requireNotBlank(sender, "sender");
        Validation.requirePositive(durationSeconds, "durationSeconds");
    }
}
