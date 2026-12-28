package me.totalfreedom.sundries.sign;

import java.util.List;
import java.util.Optional;

import org.bukkit.entity.Player;

import me.totalfreedom.sundries.mail.MailService;

/**
 * {@code [Mail]}, which shows the first page of the player's inbox, like {@code /mail read}.
 */
public class MailSign implements SignHandler
{
    private final MailService mail;

    public MailSign(MailService mail)
    {
        this.mail = mail;
    }

    @Override
    public String name()
    {
        return "Mail";
    }

    @Override
    public String permission()
    {
        return "tfm.player.mail";
    }

    @Override
    public Optional<String> validate(List<String> lines)
    {
        return Optional.empty();
    }

    @Override
    public Optional<String> use(Player player, List<String> lines)
    {
        mail.showInbox(player, 1);
        return Optional.empty();
    }
}
