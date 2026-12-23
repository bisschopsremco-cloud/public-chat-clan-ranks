package com.publicchatclanranks;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

@ConfigGroup(PublicChatClanRanksConfig.GROUP)
public interface PublicChatClanRanksConfig extends Config
{
	String GROUP = "public-chat-clan-ranks";

	@ConfigItem(
		keyName = "publicChat",
		name = "Public chat",
		description = "Show the rank icon in front of clan members' names in public chat messages",
		position = 1
	)
	default boolean publicChat()
	{
		return true;
	}

	@ConfigItem(
		keyName = "chatInput",
		name = "Chat input line",
		description = "Show your own rank icon in front of your name where you type",
		position = 2
	)
	default boolean chatInput()
	{
		return true;
	}
}
