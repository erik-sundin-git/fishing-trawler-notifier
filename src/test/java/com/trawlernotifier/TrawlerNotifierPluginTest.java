package com.trawlernotifier;

import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Player;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.Notifier;
import net.runelite.client.config.Notification;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

@RunWith(MockitoJUnitRunner.Silent.class)
public class TrawlerNotifierPluginTest
{
	private static final int PORT_KHAZARD_REGION = 10545;

	@Mock
	private Client client;
	@Mock
	private Notifier notifier;
	@Mock
	private TrawlerNotifierConfig config;
	@Mock
	private Player player;
	@InjectMocks
	private TrawlerNotifierPlugin plugin;

	@Before
	public void before()
	{
		when(client.getLocalPlayer()).thenReturn(player);
		when(config.notifyStart()).thenReturn(Notification.ON);
		when(config.notifyEndingSoon()).thenReturn(Notification.ON);
		when(config.notifyEnd()).thenReturn(Notification.ON);
		when(config.notifyKraken()).thenReturn(Notification.ON);
		when(config.notifyNetRipped()).thenReturn(Notification.ON);
		when(config.endingSoonSeconds()).thenReturn(30);
		moveTo(TrawlerNotifierPlugin.SHIP_REGION_NORMAL);
	}

	@Test
	public void fullTripSendsEachNotificationOnce()
	{
		loadOverlay();
		verifySent("set sail", 1);

		tick(473); // 283.8s elapsed: just over 30s left
		verifySent("ends in about", 0);
		tick(1);
		verifySent("ends in about 30 seconds", 1);

		tick(40);
		moveTo(PORT_KHAZARD_REGION);
		tick(10);
		verifySent("ends in about", 1);
		verifySent("is over", 1);

		moveTo(TrawlerNotifierPlugin.SHIP_REGION_NORMAL);
		loadOverlay();
		verifySent("set sail", 2);
	}

	@Test
	public void sinkingRegionAndOverlayReloadDoNotEndOrRestartTrip()
	{
		loadOverlay();
		tick(100);
		moveTo(TrawlerNotifierPlugin.SHIP_REGION_SINKING);
		loadOverlay();
		tick(374);
		verifySent("set sail", 1);
		verifySent("is over", 0);
		verifySent("ends in about", 1);
	}

	@Test
	public void logoutClearsTripSilently()
	{
		loadOverlay();
		GameStateChanged event = new GameStateChanged();
		event.setGameState(GameState.LOGIN_SCREEN);
		plugin.onGameStateChanged(event);
		moveTo(PORT_KHAZARD_REGION);
		tick(1);
		verify(notifier, never()).notify(any(Notification.class), contains("is over"));
	}

	@Test
	public void nothingIsSentOutsideATrip()
	{
		tick(1000);
		verifyNoInteractions(notifier);
	}

	@Test
	public void krakenNotifiesOnEachAttack()
	{
		chat(ChatMessageType.GAMEMESSAGE, "<col=ff0000>The Kraken is attacking!</col>");
		verifySent("Kraken", 1);
		chat(ChatMessageType.GAMEMESSAGE, "The Kraken is attacking!");
		verifySent("Kraken", 2);
	}

	@Test
	public void krakenIgnoresPlayerChatAndOtherLocations()
	{
		chat(ChatMessageType.PUBLICCHAT, "The Kraken is attacking!");
		moveTo(PORT_KHAZARD_REGION);
		chat(ChatMessageType.GAMEMESSAGE, "The Kraken is attacking!");
		verifyNoInteractions(notifier);
	}

	@Test
	public void netNotifiesEachTimeItRipsButNotWhenRepaired()
	{
		netStatus(TrawlerNotifierPlugin.NET_RIPPED);
		verifySent("net has ripped", 1);
		netStatus(0);
		verifySent("net has ripped", 1);
		netStatus(TrawlerNotifierPlugin.NET_RIPPED);
		verifySent("net has ripped", 2);
	}

	@Test
	public void netIgnoresOtherVarbitsAndLocations()
	{
		VarbitChanged event = new VarbitChanged();
		event.setVarbitId(VarbitID.TRAWLER_TIMEINFO);
		event.setValue(1);
		plugin.onVarbitChanged(event);
		moveTo(PORT_KHAZARD_REGION);
		netStatus(TrawlerNotifierPlugin.NET_RIPPED);
		verifyNoInteractions(notifier);
	}

	private void netStatus(int value)
	{
		VarbitChanged event = new VarbitChanged();
		event.setVarbitId(VarbitID.TRAWLER_NETINFO);
		event.setValue(value);
		plugin.onVarbitChanged(event);
	}

	private void chat(ChatMessageType type, String message)
	{
		ChatMessage event = new ChatMessage();
		event.setType(type);
		event.setMessage(message);
		plugin.onChatMessage(event);
	}

	private void loadOverlay()
	{
		WidgetLoaded event = new WidgetLoaded();
		event.setGroupId(InterfaceID.TRAWLER_OVERLAY);
		plugin.onWidgetLoaded(event);
	}

	private void tick(int count)
	{
		for (int i = 0; i < count; i++)
		{
			plugin.onGameTick(new GameTick());
		}
	}

	private void moveTo(int region)
	{
		when(player.getWorldLocation()).thenReturn(WorldPoint.fromRegion(region, 32, 32, 0));
	}

	private void verifySent(String text, int count)
	{
		verify(notifier, times(count)).notify(any(Notification.class), contains(text));
	}
}
