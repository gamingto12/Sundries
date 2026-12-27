package me.totalfreedom.sundries.mail;

import java.time.Instant;
import java.util.UUID;

/**
 * One mail in a player's inbox. {@code sender} is the all-zero UUID when the console sent it.
 */
public record Mail(UUID id, UUID recipient, UUID sender, String message, Instant sentAt, boolean read)
{
    public Mail markedRead()
    {
        return new Mail(id, recipient, sender, message, sentAt, true);
    }
}
