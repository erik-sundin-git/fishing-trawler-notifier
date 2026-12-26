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
}
