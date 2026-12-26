package com.trawlernotifier;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Notification;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

@ConfigGroup("trawler-notifier")
public interface TrawlerNotifierConfig extends Config
{
	@ConfigItem(
		keyName = "notifyStart",
		name = "Trip started",
		description = "Notify when the trawler sets sail",
		position = 1
	)
	default Notification notifyStart()
	{
		return Notification.ON;
	}

	@ConfigItem(
		keyName = "notifyEndingSoon",
		name = "Trip ending soon",
		description = "Notify shortly before the trip ends",
		position = 2
	)
	default Notification notifyEndingSoon()
	{
		return Notification.ON;
	}

	@Range(min = 1, max = 300)
	@Units(Units.SECONDS)
	@ConfigItem(
		keyName = "endingSoonSeconds",
		name = "Ending soon warning",
		description = "How long before the end to send the ending soon notification",
		position = 3
	)
	default int endingSoonSeconds()
	{
		return 30;
	}

	@ConfigItem(
		keyName = "notifyEnd",
		name = "Trip over",
		description = "Notify when the trip is over, including when the boat sinks",
		position = 4
	)
	default Notification notifyEnd()
	{
		return Notification.ON;
	}

	@ConfigItem(
		keyName = "notifyKraken",
		name = "Kraken attacking",
		description = "Notify when the Kraken attacks the trawler",
		position = 5
	)
	default Notification notifyKraken()
	{
		return Notification.ON;
	}

	@ConfigItem(
		keyName = "notifyNetRipped",
		name = "Net ripped",
		description = "Notify when the trawler net rips and needs repairing",
		position = 6
	)
	default Notification notifyNetRipped()
	{
		return Notification.ON;
	}

	@ConfigItem(
		keyName = "showReturnTimer",
		name = "Return timer",
		description = "At the Port Khazard docks, show how long until the trawler is back, based on Murphy's announcements",
		position = 7
	)
	default boolean showReturnTimer()
	{
		return true;
	}

	@ConfigItem(
		keyName = "notifyStartingSoon",
		name = "Trip starting soon",
		description = "At the Port Khazard docks, notify shortly before the trawler leaves",
		position = 8
	)
	default Notification notifyStartingSoon()
	{
		return Notification.ON;
	}

	@Range(min = 1, max = 360)
	@Units(Units.SECONDS)
	@ConfigItem(
		keyName = "startingSoonSeconds",
		name = "Starting soon warning",
		description = "How long before the trawler leaves to send the starting soon notification. Above 60 seconds this is an estimate",
		position = 9
	)
	default int startingSoonSeconds()
	{
		return 30;
	}
}
