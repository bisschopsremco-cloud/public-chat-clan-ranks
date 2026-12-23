package com.publicchatclanranks;

import com.google.inject.Provides;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.EnumID;
import net.runelite.api.FontTypeFace;
import net.runelite.api.GameState;
import net.runelite.api.MessageNode;
import net.runelite.api.Player;
import net.runelite.api.clan.ClanMember;
import net.runelite.api.clan.ClanSettings;
import net.runelite.api.clan.ClanTitle;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.ClanChannelChanged;
import net.runelite.api.events.ScriptCallbackEvent;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetTextAlignment;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.ChatIconManager;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.util.Text;

@PluginDescriptor(
	name = "Public Chat Clan Ranks",
	description = "Shows clan rank icons in front of clan members' names in public chat and on your chat input line",
	tags = {"clan", "rank", "icon", "chat", "chatbox", "public"}
)
public class PublicChatClanRanksPlugin extends Plugin
{
	// The size the game designed the rank icons for. ChatIconManager's own clan icons are cropped to 11x11.
	private static final int ICON_SIZE = 13;
	// Empty space between the icon and the name
	private static final int ICON_GAP = 1;
	// The game rests chat icons on the text baseline. Moving them down centers them on the text, like in clan chat.
	private static final int ICON_OFFSET_Y = 2;

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ChatIconManager chatIconManager;

	@Inject
	private SpriteManager spriteManager;

	@Inject
	private PublicChatClanRanksConfig config;

	// Every tag this plugin has put in front of a name, so that they can be recognised and removed again
	private final Set<String> usedTags = new HashSet<>();

	// Clan title id to chat icon id. Chat icons can't be unregistered, so this is kept when the plugin is turned off.
	private final Map<Integer, Integer> chatIcons = new HashMap<>();

	@Provides
	PublicChatClanRanksConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(PublicChatClanRanksConfig.class);
	}

	@Override
	protected void startUp()
	{
		clientThread.invoke(() -> updateAll(config.publicChat(), config.chatInput()));
	}

	@Override
	protected void shutDown()
	{
		clientThread.invoke(() -> updateAll(false, false));
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (PublicChatClanRanksConfig.GROUP.equals(event.getGroup()))
		{
			clientThread.invoke(() -> updateAll(config.publicChat(), config.chatInput()));
		}
	}

	@Subscribe
	public void onClanChannelChanged(ClanChannelChanged event)
	{
		// Clan data arrives after login, so messages may already be in the chatbox
		if (!event.isGuest())
		{
			clientThread.invokeLater(() -> updateAll(config.publicChat(), config.chatInput()));
		}
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		if (config.publicChat() && isPublicChat(event.getType()))
		{
			updateMessage(event.getMessageNode(), true);
		}
	}

	@Subscribe
	public void onScriptCallbackEvent(ScriptCallbackEvent event)
	{
		// Fired each time the game rebuilds the input line, which drops our icon
		if (config.chatInput() && "setChatboxInput".equals(event.getEventName()))
		{
			updateInput(true);
		}
	}

	private void updateAll(boolean publicChat, boolean chatInput)
	{
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}

		boolean changed = false;
		for (MessageNode node : client.getMessages())
		{
			if (isPublicChat(node.getType()))
			{
				changed |= updateMessage(node, publicChat);
			}
		}

		if (changed)
		{
			client.refreshChat();
		}

		updateInput(chatInput);
	}

	private boolean updateMessage(MessageNode node, boolean showIcon)
	{
		String current = node.getName();
		if (current == null || current.isEmpty())
		{
			return false;
		}

		// The name may already have our icon, e.g. when the Chat History plugin replays messages
		String name = removeRankTag(current);
		if (showIcon)
		{
			name = rankTag(Text.sanitize(name)) + name;
		}

		if (name.equals(current))
		{
			return false;
		}

		node.setName(name);
		return true;
	}

	private void updateInput(boolean showIcon)
	{
		Widget input = client.getWidget(InterfaceID.Chatbox.INPUT);
		Player player = client.getLocalPlayer();
		if (input == null || player == null || player.getName() == null)
		{
			return;
		}

		String current = input.getText();
		// Without a colon this is the "You must set a name" prompt
		if (current == null || current.indexOf(':') == -1)
		{
			return;
		}

		String text = removeRankTag(current);
		if (showIcon)
		{
			text = rankTag(player.getName()) + text;
		}

		if (text.equals(current))
		{
			return;
		}

		input.setText(text);

		// The game right-aligns text that is too wide so the cursor stays visible, but it measured without our icon
		FontTypeFace font = input.getFont();
		if (font != null && font.getTextWidth(text) > input.getWidth())
		{
			input.setXTextAlignment(WidgetTextAlignment.RIGHT);
		}
	}

	/**
	 * Get the image tag for a player's clan rank, or an empty string if they are not in the local player's clan.
	 */
	private String rankTag(String playerName)
	{
		ClanSettings clan = client.getClanSettings();
		if (clan == null)
		{
			return "";
		}

		ClanMember member = clan.findMember(playerName);
		if (member == null)
		{
			return "";
		}

		ClanTitle title = clan.titleForRank(member.getRank());
		int icon = title == null ? -1 : iconIndex(title);
		if (icon == -1)
		{
			return "";
		}

		String tag = "<img=" + icon + ">";
		usedTags.add(tag);
		return tag;
	}

	private int iconIndex(ClanTitle title)
	{
		Integer chatIcon = chatIcons.get(title.getId());
		if (chatIcon == null)
		{
			int spriteId = client.getEnum(EnumID.CLAN_RANK_GRAPHIC).getIntValue(title.getId());
			BufferedImage sprite = spriteId == -1 ? null : spriteManager.getSprite(spriteId, 0);
			if (sprite == null)
			{
				return -1;
			}

			chatIcon = chatIconManager.reserveChatIcon();
			chatIconManager.updateChatIcon(chatIcon, createIcon(sprite));
			client.getModIcons()[chatIconManager.chatIconIndex(chatIcon)].setOffsetY(ICON_OFFSET_Y);
			chatIcons.put(title.getId(), chatIcon);
		}

		return chatIconManager.chatIconIndex(chatIcon);
	}

	static BufferedImage createIcon(BufferedImage sprite)
	{
		BufferedImage icon = new BufferedImage(ICON_SIZE + ICON_GAP, ICON_SIZE, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = icon.createGraphics();
		graphics.drawImage(sprite, (ICON_SIZE - sprite.getWidth()) / 2, (ICON_SIZE - sprite.getHeight()) / 2, null);
		graphics.dispose();
		return icon;
	}

	private String removeRankTag(String text)
	{
		int end = text.indexOf('>') + 1;
		return end > 0 && usedTags.contains(text.substring(0, end)) ? text.substring(end) : text;
	}

	private static boolean isPublicChat(ChatMessageType type)
	{
		return type == ChatMessageType.PUBLICCHAT
			|| type == ChatMessageType.MODCHAT
			|| type == ChatMessageType.AUTOTYPER
			|| type == ChatMessageType.MODAUTOTYPER;
	}
}
