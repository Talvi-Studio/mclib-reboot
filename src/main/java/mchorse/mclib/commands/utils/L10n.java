package mchorse.mclib.commands.utils;

import net.minecraft.command.CommandSource;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.IFormattableTextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.util.text.TextFormatting;

/**
 * Localization utils
 *
 * This class provides shortcuts for sending messages to players. Pretty tired
 * of typing a lot of characters with provided API.
 *
 * API should be clear, short and concise.
 */
public class L10n
{
    public static String ERROR_MARKER = "§4(§cX§4)§r ";
    public static String SUCCESS_MARKER = "§2(§aV§2)§r ";
    public static String INFO_MARKER = "§9(§bi§9)§r ";

    private final String id;

    public L10n(String id)
    {
        this.id = id;
    }

    /**
     * Send a translated message to player
     */
    public void send(CommandSource sender, String key, Object... objects)
    {
        sender.sendSuccess(new TranslationTextComponent(key, objects), false);
    }

    /**
     * Send a translated message to player
     */
    public void sendColored(CommandSource sender, TextFormatting color, String key, Object... objects)
    {
        ITextComponent text = new TranslationTextComponent(key, objects);
        text = text.copy().withStyle(color);

        sender.sendSuccess(text, false);
    }

    /**
     * Send error message to the sender
     */
    public void error(CommandSource sender, String key, Object... objects)
    {
        sender.sendFailure(this.error(key, objects));
    }

    /**
     * Get error message
     */
    public ITextComponent error(String key, Object... objects)
    {
        return this.messageWithMarker(ERROR_MARKER, this.id + ".error." + key, objects);
    }

    /**
     * Send success message to the sender
     */
    public void success(CommandSource sender, String key, Object... objects)
    {
        this.sendWithMarker(sender, SUCCESS_MARKER, this.id + ".success." + key, objects);
    }

    /**
     * Get success message
     */
    public ITextComponent success(String key, Object... objects)
    {
        return this.messageWithMarker(SUCCESS_MARKER, this.id + ".success." + key, objects);
    }

    /**
     * Send informing message to the sender
     */
    public void info(CommandSource sender, String key, Object... objects)
    {
        this.sendWithMarker(sender, INFO_MARKER, this.id + ".info." + key, objects);
    }

    /**
     * Get informing message
     */
    public ITextComponent info(String key, Object... objects)
    {
        return  this.messageWithMarker(INFO_MARKER, this.id + ".info." + key, objects);
    }

    /**
     * Send a message with given marker
     */
    public void sendWithMarker(CommandSource sender, String marker, String key, Object... objects)
    {
        sender.sendSuccess(this.messageWithMarker(marker, key, objects), false);
    }

    public ITextComponent messageWithMarker(String marker, String key, Object... objects)
    {
        IFormattableTextComponent message = new StringTextComponent(marker);
        IFormattableTextComponent string = new TranslationTextComponent(key, objects);

        string.withStyle(TextFormatting.GRAY);

        message.append(string);

        return message;
    }
}