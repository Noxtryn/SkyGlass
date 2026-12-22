package dev.skyglass.chat;

/** The tabs of the glass chat. {@code command} is what Hypixel needs to move your outgoing messages into that channel. */
public enum ChatChannel {
	ALL("All", null, 0xB8C4D6, "Every message"),
	PUBLIC("Public", "chat all", 0xE8EEF8, "Messages from other players"),
	PARTY("Party", "chat party", 0x6FA8FF, "Party messages and notices"),
	GUILD("Guild", "chat guild", 0x5BE58A, "Guild and officer messages"),
	/** 5.8.2: no channel switch at Hypixel - what you type in this tab goes out with /cc (chat/CoopChat). */
	COOP("Co-op", "cc", CoopChat.COLOR, "Messages of your SkyBlock co-op");

	public final String label;
	public final String command;
	public final int color;
	public final String description;

	ChatChannel(String label, String command, int color, String description) {
		this.label = label;
		this.command = command;
		this.color = color;
		this.description = description;
	}
}
