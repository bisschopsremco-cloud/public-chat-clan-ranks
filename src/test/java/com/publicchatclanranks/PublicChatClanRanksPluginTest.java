package com.publicchatclanranks;

import java.awt.image.BufferedImage;
import java.util.List;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.EnumComposition;
import net.runelite.api.EnumID;
import net.runelite.api.FontTypeFace;
import net.runelite.api.GameState;
import net.runelite.api.IndexedSprite;
import net.runelite.api.IterableHashTable;
import net.runelite.api.MessageNode;
import net.runelite.api.Player;
import net.runelite.api.clan.ClanMember;
import net.runelite.api.clan.ClanRank;
import net.runelite.api.clan.ClanSettings;
import net.runelite.api.clan.ClanTitle;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.ScriptCallbackEvent;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetTextAlignment;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.ChatIconManager;
import net.runelite.client.game.SpriteManager;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RunWith(MockitoJUnitRunner.Silent.class)
public class PublicChatClanRanksPluginTest
{
	private static final String TAG = "<img=100>";

	@Mock
	private Client client;
	@Mock
	private ClientThread clientThread;
	@Mock
	private ChatIconManager chatIconManager;
	@Mock
	private SpriteManager spriteManager;
	@Mock
	private PublicChatClanRanksConfig config;
	@Mock
	private ClanSettings clan;
	@Mock
	private Widget input;
	@Mock
	private FontTypeFace font;

	@InjectMocks
	private PublicChatClanRanksPlugin plugin;

	private final IndexedSprite[] modIcons = new IndexedSprite[101];
	private String inputText;

	@Before
	public void before()
	{
		ClanMember member = mock(ClanMember.class);
		ClanTitle title = new ClanTitle(126, "Owner");
		when(member.getRank()).thenReturn(ClanRank.OWNER);
		when(clan.findMember("Zezima")).thenReturn(member);
		when(clan.titleForRank(ClanRank.OWNER)).thenReturn(title);
		EnumComposition rankSprites = mock(EnumComposition.class);
		when(client.getEnum(EnumID.CLAN_RANK_GRAPHIC)).thenReturn(rankSprites);
		when(rankSprites.getIntValue(126)).thenReturn(3000);
		when(spriteManager.getSprite(3000, 0)).thenReturn(sprite(13, 13));
		when(chatIconManager.reserveChatIcon()).thenReturn(5);
		when(chatIconManager.chatIconIndex(5)).thenReturn(100);
		modIcons[100] = mock(IndexedSprite.class);
		when(client.getModIcons()).thenReturn(modIcons);
		when(client.getClanSettings()).thenReturn(clan);
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);

		Player player = mock(Player.class);
		when(player.getName()).thenReturn("Zezima");
		when(client.getLocalPlayer()).thenReturn(player);

		when(client.getWidget(InterfaceID.Chatbox.INPUT)).thenReturn(input);
		when(input.getText()).thenAnswer(i -> inputText);
		when(input.setText(anyString())).thenAnswer(i ->
		{
			inputText = i.getArgument(0);
			return input;
		});
		when(input.getFont()).thenReturn(font);
		when(input.getWidth()).thenReturn(495);

		when(config.publicChat()).thenReturn(true);
		when(config.chatInput()).thenReturn(true);
		doAnswer(i ->
		{
			((Runnable) i.getArgument(0)).run();
			return null;
		}).when(clientThread).invoke(any(Runnable.class));
	}

	private static BufferedImage sprite(int width, int height)
	{
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		for (int x = 0; x < width; x++)
		{
			for (int y = 0; y < height; y++)
			{
				image.setRGB(x, y, 0xFF0000FF);
			}
		}
		return image;
	}

	private static void assertIconArea(BufferedImage icon, int left, int top, int width, int height)
	{
		assertEquals(14, icon.getWidth());
		assertEquals(13, icon.getHeight());
		for (int x = 0; x < icon.getWidth(); x++)
		{
			for (int y = 0; y < icon.getHeight(); y++)
			{
				boolean inside = x >= left && x < left + width && y >= top && y < top + height;
				assertEquals(x + "," + y, inside ? 0xFF0000FF : 0, icon.getRGB(x, y));
			}
		}
	}

	private static MessageNode message(ChatMessageType type, String initialName)
	{
		String[] name = {initialName};
		MessageNode node = mock(MessageNode.class);
		when(node.getType()).thenReturn(type);
		when(node.getName()).thenAnswer(i -> name[0]);
		doAnswer(i -> name[0] = i.getArgument(0)).when(node).setName(anyString());
		return node;
	}

	private String receive(ChatMessageType type, String name)
	{
		MessageNode node = message(type, name);
		plugin.onChatMessage(new ChatMessage(node, type, name, "hi", "", 0));
		return node.getName();
	}

	private void rebuildInput(String text)
	{
		inputText = text;
		ScriptCallbackEvent event = new ScriptCallbackEvent();
		event.setEventName("setChatboxInput");
		plugin.onScriptCallbackEvent(event);
	}

	@SuppressWarnings("unchecked")
	private void setMessages(MessageNode... nodes)
	{
		IterableHashTable<MessageNode> table = mock(IterableHashTable.class);
		when(table.iterator()).thenAnswer(i -> List.of(nodes).iterator());
		when(client.getMessages()).thenReturn(table);
	}

	@Test
	public void clanMemberGetsIconInPublicChat()
	{
		assertEquals(TAG + "Zezima", receive(ChatMessageType.PUBLICCHAT, "Zezima"));
	}

	@Test
	public void accountIconIsKept()
	{
		assertEquals(TAG + "<img=2>Zezima", receive(ChatMessageType.PUBLICCHAT, "<img=2>Zezima"));
	}

	@Test
	public void replayedMessageDoesNotGetSecondIcon()
	{
		String name = receive(ChatMessageType.PUBLICCHAT, "<img=2>Zezima");
		assertEquals(name, receive(ChatMessageType.PUBLICCHAT, name));
	}

	@Test
	public void othersAreUntouched()
	{
		assertEquals("Stranger", receive(ChatMessageType.PUBLICCHAT, "Stranger"));
		assertEquals("Zezima", receive(ChatMessageType.CLAN_CHAT, "Zezima"));
	}

	@Test
	public void notInClan()
	{
		when(client.getClanSettings()).thenReturn(null);
		assertEquals("Zezima", receive(ChatMessageType.PUBLICCHAT, "Zezima"));
	}

	@Test
	public void iconsNotLoadedYet()
	{
		when(spriteManager.getSprite(3000, 0)).thenReturn(null);
		assertEquals("Zezima", receive(ChatMessageType.PUBLICCHAT, "Zezima"));
	}

	@Test
	public void iconIsNotCroppedAndLeavesGapBeforeName()
	{
		assertIconArea(PublicChatClanRanksPlugin.createIcon(sprite(13, 13)), 0, 0, 13, 13);
		assertIconArea(PublicChatClanRanksPlugin.createIcon(sprite(13, 9)), 0, 2, 13, 9);
		assertIconArea(PublicChatClanRanksPlugin.createIcon(sprite(7, 13)), 3, 0, 7, 13);
	}

	@Test
	public void iconIsLoweredToCenterOnText()
	{
		receive(ChatMessageType.PUBLICCHAT, "Zezima");
		verify(modIcons[100]).setOffsetY(2);
	}

	@Test
	public void iconIsRegisteredOncePerRank()
	{
		receive(ChatMessageType.PUBLICCHAT, "Zezima");
		receive(ChatMessageType.PUBLICCHAT, "Zezima");
		verify(chatIconManager, times(1)).reserveChatIcon();
	}

	@Test
	public void publicChatCanBeDisabled()
	{
		when(config.publicChat()).thenReturn(false);
		assertEquals("Zezima", receive(ChatMessageType.PUBLICCHAT, "Zezima"));
	}

	@Test
	public void inputLineGetsIcon()
	{
		rebuildInput("Zezima: hello*");
		assertEquals(TAG + "Zezima: hello*", inputText);
		verify(input, never()).setXTextAlignment(anyInt());
	}

	@Test
	public void inputLineIsRightAlignedWhenIconMakesItTooWide()
	{
		when(font.getTextWidth(anyString())).thenReturn(500);
		rebuildInput("Zezima: hello*");
		verify(input).setXTextAlignment(WidgetTextAlignment.RIGHT);
	}

	@Test
	public void inputLineCanBeDisabled()
	{
		when(config.chatInput()).thenReturn(false);
		rebuildInput("Zezima: *");
		assertEquals("Zezima: *", inputText);
	}

	@Test
	public void togglingPluginAddsAndRemovesIcons()
	{
		MessageNode member = message(ChatMessageType.PUBLICCHAT, "<img=2>Zezima");
		MessageNode clanChat = message(ChatMessageType.CLAN_CHAT, "Zezima");
		setMessages(member, clanChat);
		inputText = "<img=2>Zezima: *";

		plugin.startUp();
		assertEquals(TAG + "<img=2>Zezima", member.getName());
		assertEquals("Zezima", clanChat.getName());
		assertEquals(TAG + "<img=2>Zezima: *", inputText);

		plugin.shutDown();
		assertEquals("<img=2>Zezima", member.getName());
		assertEquals("<img=2>Zezima: *", inputText);
	}
}
