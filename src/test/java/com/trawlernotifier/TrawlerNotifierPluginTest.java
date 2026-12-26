package com.trawlernotifier;

import net.runelite.api.ChatMessageType;
import net.runelite.api.Actor;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.OverheadTextChanged;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.Notifier;
import net.runelite.client.config.Notification;
import net.runelite.client.ui.overlay.OverlayManager;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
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
	@Mock
	private Client client;
	@Mock
	private Notifier notifier;
	@Mock
	private TrawlerNotifierConfig config;
	@Mock
	private Player player;
	@Mock
	private NPC murphy;
	@Mock
	private OverlayManager overlayManager;
	@Mock
	private ReturnTimerOverlay returnTimerOverlay;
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
		when(config.notifyStartingSoon()).thenReturn(Notification.ON);
		when(config.startingSoonSeconds()).thenReturn(30);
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
		moveTo(TrawlerNotifierPlugin.DOCK_REGION);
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
		moveTo(TrawlerNotifierPlugin.DOCK_REGION);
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
		moveTo(TrawlerNotifierPlugin.DOCK_REGION);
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
		moveTo(TrawlerNotifierPlugin.DOCK_REGION);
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

	@Test
	public void returnTimerFollowsAnnouncements()
	{
		moveTo(TrawlerNotifierPlugin.DOCK_REGION);
		assertNull(plugin.getReturnTimerText());

		say(murphy, "The ship will be back in 3 minutes!");
		assertEquals("3:00", plugin.getReturnTimerText());
		tick(50);
		say(murphy, "The ship will be back in 3 minutes!");
		assertEquals("2:30", plugin.getReturnTimerText());

		say(murphy, "The ship will be back in 1 minute!");
		assertEquals("1:00", plugin.getReturnTimerText());
		tick(50);
		say(murphy, "The ship will be back in under 1 minute!");
		assertEquals("0:30", plugin.getReturnTimerText());
		tick(50);
		assertEquals("Any moment", plugin.getReturnTimerText());

		say(murphy, "The ship is back in port!");
		assertNull(plugin.getReturnTimerText());
	}

	@Test
	public void underOneMinuteRestartsAnExpiredTimer()
	{
		moveTo(TrawlerNotifierPlugin.DOCK_REGION);
		say(murphy, "The ship will be back in 1 minute!");
		tick(100);
		say(murphy, "The ship will be back in under 1 minute!");
		assertEquals("1:00", plugin.getReturnTimerText());
		tick(201);
		assertNull(plugin.getReturnTimerText());
	}

	@Test
	public void returnTimerOnlyShowsAtDocksAndIgnoresPlayers()
	{
		moveTo(TrawlerNotifierPlugin.DOCK_REGION);
		say(player, "The ship will be back in 3 minutes!");
		assertNull(plugin.getReturnTimerText());

		say(murphy, "The ship will be back in 3 minutes!");
		moveTo(TrawlerNotifierPlugin.SHIP_REGION_NORMAL);
		assertNull(plugin.getReturnTimerText());
		moveTo(TrawlerNotifierPlugin.DOCK_REGION);
		assertEquals("3:00", plugin.getReturnTimerText());

		GameStateChanged event = new GameStateChanged();
		event.setGameState(GameState.HOPPING);
		plugin.onGameStateChanged(event);
		assertNull(plugin.getReturnTimerText());
	}

	@Test
	public void startingSoonFollowsMurphysCountdown()
	{
		moveTo(TrawlerNotifierPlugin.DOCK_REGION);
		when(config.startingSoonSeconds()).thenReturn(25);
		for (int trip = 1; trip <= 2; trip++)
		{
			say(murphy, "The ship will be back in under 1 minute!");
			tick(100);
			say(murphy, "The ship is back in port!");
			say(murphy, "The ship will leave in 1 minute!");
			tick(50);
			say(murphy, "The ship will leave in 30 seconds!");
			tick(8);
			verifySent("leaves in about 25 seconds", trip - 1);
			tick(5);
			verifySent("leaves in about 25 seconds", trip);
			say(murphy, "The ship will leave in 20 seconds!");
			tick(33);
			verifySent("leaves in about", trip);
		}
	}

	@Test
	public void longStartingSoonWarningIsEstimatedFromReturnAndSentOnce()
	{
		moveTo(TrawlerNotifierPlugin.DOCK_REGION);
		when(config.startingSoonSeconds()).thenReturn(120);
		say(murphy, "The ship will be back in 2 minutes!");
		tick(100);
		verifySent("leaves in about", 0);
		say(murphy, "The ship will be back in 1 minute!");
		tick(1);
		verifySent("leaves in about 120 seconds", 1);
		say(murphy, "The ship will be back in under 1 minute!");
		tick(100);
		say(murphy, "The ship is back in port!");
		say(murphy, "The ship will leave in 1 minute!");
		tick(100);
		verifySent("leaves in about", 1);
	}

	@Test
	public void startingSoonIsOnlySentAtTheDocks()
	{
		moveTo(12850);
		say(murphy, "The ship will leave in 20 seconds!");
		tick(33);
		verifyNoInteractions(notifier);
	}

	private void say(Actor actor, String text)
	{
		plugin.onOverheadTextChanged(new OverheadTextChanged(actor, text));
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
