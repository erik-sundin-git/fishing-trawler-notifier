package com.trawlernotifier;

import com.google.inject.Provides;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.Constants;
import net.runelite.api.GameState;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.OverheadTextChanged;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.Notifier;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.OverlayManager;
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
	static final int DOCK_REGION = 10545;
	// Value of VarbitID.TRAWLER_NETINFO for which the game's overlay shows "Net: Ripped!"
	static final int NET_RIPPED = 1;
	static final String KRAKEN_MESSAGE = "The Kraken is attacking!";

	private static final Pattern SHIP_BACK_IN = Pattern.compile("The ship will be back in (?:(\\d+) minutes?|under 1 minute)!");
	private static final Pattern SHIP_LEAVES_IN = Pattern.compile("The ship will leave in (\\d+) (minute|second)s?!");
	private static final int TICKS_PER_MINUTE = 60_000 / Constants.GAME_TICK_LENGTH;
	// How long the ship stays in port between trips
	private static final int DOCKED_TICKS = TICKS_PER_MINUTE;

	@Inject
	private Client client;

	@Inject
	private Notifier notifier;

	@Inject
	private TrawlerNotifierConfig config;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private ReturnTimerOverlay returnTimerOverlay;

	private boolean tripActive;
	private boolean endingSoonSent;
	private int ticksElapsed;

	private boolean returnTimerActive;
	private int returnTicksLeft;
	// Minutes in Murphy's latest announcement, 0 for "under 1 minute"
	private int announcedMinutes;

	// Ticks until the ship leaves according to Murphy, 0 when he is not counting down
	private int leaveTicksLeft;
	private boolean startingSoonSent;

	@Override
	protected void startUp()
	{
		reset();
		overlayManager.add(returnTimerOverlay);
	}

	@Override
	protected void shutDown()
	{
		overlayManager.remove(returnTimerOverlay);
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
		checkStartingSoon();

		// Drop a timer that ran out a minute ago: the ship's return was missed
		if (returnTimerActive && --returnTicksLeft < -TICKS_PER_MINUTE)
		{
			clearReturnTimer();
			startingSoonSent = false;
		}

		if (leaveTicksLeft > 0 && --leaveTicksLeft == 0)
		{
			startingSoonSent = false;
		}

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
	public void onOverheadTextChanged(OverheadTextChanged event)
	{
		if (!(event.getActor() instanceof NPC))
		{
			return;
		}

		String text = Text.removeTags(event.getOverheadText());
		Matcher matcher = SHIP_BACK_IN.matcher(text);
		if (matcher.matches())
		{
			log.debug("Murphy: {} (timer at {} ticks)", text, returnTicksLeft);
			updateReturnTimer(matcher.group(1) == null ? 0 : Integer.parseInt(matcher.group(1)));
		}
		else if (text.equals("The ship is back in port!"))
		{
			log.debug("Murphy: {} (timer at {} ticks)", text, returnTicksLeft);
			clearReturnTimer();
		}
		else if ((matcher = SHIP_LEAVES_IN.matcher(text)).matches())
		{
			log.debug("Murphy: {} (timer at {} ticks)", text, leaveTicksLeft);
			clearReturnTimer();
			int seconds = Integer.parseInt(matcher.group(1)) * (matcher.group(2).equals("minute") ? 60 : 1);
			leaveTicksLeft = seconds * 1000 / Constants.GAME_TICK_LENGTH;
		}
	}

	private void checkStartingSoon()
	{
		if (startingSoonSent || getRegion() != DOCK_REGION)
		{
			return;
		}

		int ticks;
		if (leaveTicksLeft > 0)
		{
			ticks = leaveTicksLeft;
		}
		else if (returnTimerActive)
		{
			ticks = Math.max(returnTicksLeft, 0) + DOCKED_TICKS;
		}
		else
		{
			return;
		}

		// Round up, so that a warning is not sent before its time
		int seconds = (ticks * Constants.GAME_TICK_LENGTH + 999) / 1000;
		// While the ship is out, only warnings longer than its stay in port can be due
		boolean due = seconds <= config.startingSoonSeconds()
			&& (leaveTicksLeft > 0 || config.startingSoonSeconds() > 60);
		if (due)
		{
			startingSoonSent = true;
			notifier.notify(config.notifyStartingSoon(),
				"The Fishing Trawler leaves in about " + seconds + " seconds!");
		}
	}

	private void updateReturnTimer(int minutes)
	{
		// Repeats of the same announcement must not restart the countdown
		if (returnTimerActive && minutes == announcedMinutes)
		{
			return;
		}

		// The ship is out again, so this counts towards its next departure
		if (leaveTicksLeft > 0 || minutes > announcedMinutes)
		{
			leaveTicksLeft = 0;
			startingSoonSent = false;
		}

		if (minutes > 0)
		{
			returnTicksLeft = minutes * TICKS_PER_MINUTE;
		}
		else if (!returnTimerActive || returnTicksLeft <= 0 || returnTicksLeft > TICKS_PER_MINUTE)
		{
			returnTicksLeft = TICKS_PER_MINUTE;
		}
		announcedMinutes = minutes;
		returnTimerActive = true;
	}

	private void clearReturnTimer()
	{
		returnTimerActive = false;
		returnTicksLeft = 0;
		announcedMinutes = 0;
	}

	/**
	 * @return the time until the trawler is back, or null when there is nothing to show
	 */
	String getReturnTimerText()
	{
		if (!returnTimerActive || getRegion() != DOCK_REGION)
		{
			return null;
		}

		int seconds = returnTicksLeft * Constants.GAME_TICK_LENGTH / 1000;
		return seconds > 0 ? String.format("%d:%02d", seconds / 60, seconds % 60) : "Any moment";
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
		int region = getRegion();
		return region == SHIP_REGION_NORMAL || region == SHIP_REGION_SINKING;
	}

	private int getRegion()
	{
		Player player = client.getLocalPlayer();
		return player == null ? -1 : player.getWorldLocation().getRegionID();
	}

	private void reset()
	{
		tripActive = false;
		endingSoonSent = false;
		ticksElapsed = 0;
		clearReturnTimer();
		leaveTicksLeft = 0;
		startingSoonSent = false;
	}

	@Provides
	TrawlerNotifierConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(TrawlerNotifierConfig.class);
	}
}
