package com.publicchatclanranks;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

/**
 * Starts a development RuneLite client with the plugin loaded.
 */
public class PublicChatClanRanksLauncher
{
	@SuppressWarnings("unchecked")
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(PublicChatClanRanksPlugin.class);
		RuneLite.main(args);
	}
}
