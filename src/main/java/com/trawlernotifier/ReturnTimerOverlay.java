package com.trawlernotifier;

import java.awt.Dimension;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;

class ReturnTimerOverlay extends OverlayPanel
{
	private final TrawlerNotifierPlugin plugin;
	private final TrawlerNotifierConfig config;

	@Inject
	ReturnTimerOverlay(TrawlerNotifierPlugin plugin, TrawlerNotifierConfig config)
	{
		super(plugin);
		this.plugin = plugin;
		this.config = config;
		setPosition(OverlayPosition.TOP_LEFT);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		String text = plugin.getReturnTimerText();
		if (text == null || !config.showReturnTimer())
		{
			return null;
		}

		panelComponent.getChildren().add(LineComponent.builder()
			.left("Trawler back in:")
			.right(text)
			.build());
		return super.render(graphics);
	}
}
