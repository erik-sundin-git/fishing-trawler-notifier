# Fishing Trawler Notifier

RuneLite plugin that sends notifications for the Fishing Trawler minigame:

- **Trip starting soon**: a configurable number of seconds before the trawler leaves (default 30), while you are at the docks
- **Trip started**: the boat has set sail
- **Trip ending soon**: a configurable number of seconds before the end (default 30)
- **Trip over**: you have left the boat, whether the trip succeeded or the boat sank
- **Kraken attacking**: the Kraken has attacked the boat
- **Net ripped**: the trawler net has ripped and needs repairing

While you wait at the Port Khazard docks, it also shows a timer for when the trawler is back,
based on Murphy's announcements. The timer appears after the first announcement you see.

Each one can be turned off or customised separately in the plugin's settings.

## Development

    nix-shell --run './gradlew test'   # unit tests
    nix-shell --run './gradlew run'    # RuneLite with the plugin loaded
