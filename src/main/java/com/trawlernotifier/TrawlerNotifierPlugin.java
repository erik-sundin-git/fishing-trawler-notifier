package com.trawlernotifier;

import com.google.inject.Provides;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.Constants;
import net.runelite.api.GameState;
import net.runelite.api.Player;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.Notifier;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.util.Text;

@Slf4j
@PluginDescriptor(
	name = "Fishing Trawler Notifier",
	description = "Notifies you when a Fishing Trawler minigame trip starts, is about to end, and is over, and when the Kraken attacks or the net rips",
	tags = {"fishing", "trawler", "minigame", "notification", "angler", "kraken", "port khazard"}
)
public class TrawlerNotifierPlugin extends Plugin
{
	// Same regions and trip length as RuneLite's own Fishing plugin uses for its trawler timer
	static final int SHIP_REGION_NORMAL = 7499;
	static final int SHIP_REGION_SINKING = 8011;
	static final int TRIP_SECONDS = 314;
	// Value of VarbitID.TRAWLER_NETINFO for which the game's overlay shows "Net: Ripped!"
	static final int NET_RIPPED = 1;
	static final String KRAKEN_MESSAGE = "The Kraken is attacking!";

	@Inject
	private Client client;

	@Inject
	private Notifier notifier;

	@Inject
	private TrawlerNotifierConfig config;

	private boolean tripActive;
	private boolean endingSoonSent;
	private int ticksElapsed;

	@Override
	protected void startUp()
	{
		reset();
	}

	@Override
	protected void shutDown()
	{
		reset();
	}

	@Subscribe
	public void onWidgetLoaded(WidgetLoaded event)
	{
		// The overlay may load again mid-trip, which must not restart the countdown
		if (event.getGroupId() != InterfaceID.TRAWLER_OVERLAY || tripActive)
		{
			return;
		}

		log.debug("Trawler trip started");
		reset();
		tripActive = true;
		notifier.notify(config.notifyStart(), "The Fishing Trawler has set sail!");
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		if (!tripActive)
		{
			return;
		}

		if (!isOnTrawler())
		{
			log.debug("Trawler trip over after {} ticks", ticksElapsed);
			reset();
			notifier.notify(config.notifyEnd(), "The Fishing Trawler trip is over!");
			return;
		}

		ticksElapsed++;

		int secondsLeft = TRIP_SECONDS - ticksElapsed * Constants.GAME_TICK_LENGTH / 1000;
		if (!endingSoonSent && secondsLeft <= config.endingSoonSeconds())
		{
			endingSoonSent = true;
			notifier.notify(config.notifyEndingSoon(),
				"The Fishing Trawler trip ends in about " + Math.max(secondsLeft, 0) + " seconds!");
		}
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		// Only game messages count, so players typing the same text can't trigger it
		if (event.getType() != ChatMessageType.GAMEMESSAGE && event.getType() != ChatMessageType.SPAM)
		{
			return;
		}

		if (Text.removeTags(event.getMessage()).contains(KRAKEN_MESSAGE) && isOnTrawler())
		{
			log.debug("Kraken attacking");
			notifier.notify(config.notifyKraken(), "The Kraken is attacking the trawler!");
		}
	}

	@Subscribe
	public void onVarbitChanged(VarbitChanged event)
	{
		if (event.getVarbitId() == VarbitID.TRAWLER_NETINFO && event.getValue() == NET_RIPPED && isOnTrawler())
		{
			log.debug("Trawler net ripped");
			notifier.notify(config.notifyNetRipped(), "The trawler net has ripped!");
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		GameState state = event.getGameState();
		if (state == GameState.LOGIN_SCREEN || state == GameState.HOPPING)
		{
			reset();
		}
	}

	private boolean isOnTrawler()
	{
		Player player = client.getLocalPlayer();
		if (player == null)
		{
			return false;
		}

		int region = player.getWorldLocation().getRegionID();
		return region == SHIP_REGION_NORMAL || region == SHIP_REGION_SINKING;
	}

	private void reset()
	{
		tripActive = false;
		endingSoonSent = false;
		ticksElapsed = 0;
	}

	@Provides
	TrawlerNotifierConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(TrawlerNotifierConfig.class);
	}
}
