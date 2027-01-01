package dev.skyglass;

import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.List;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.settings.SettingsScreen;
import dev.skyglass.data.PageStore;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** {@code /skyglass} - settings, demo screens, cache control. */
public final class SkyGlassCommands {
	private SkyGlassCommands() {
	}

	private static int report(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source, List<String> lines) {
		for (String line : lines) source.sendFeedback(Component.literal(line));
		return 1;
	}

	public static void init() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) -> {
			var root = dispatcher.register(
				ClientCommands.literal("skyglass")
						.executes(c -> {
							Minecraft mc = c.getSource().getClient();
							mc.execute(() -> mc.gui.setScreen(new SettingsScreen(null)));
							return 1;
						})
						.then(ClientCommands.literal("gif").executes(c -> {
							Minecraft mc = c.getSource().getClient();
							mc.execute(() -> mc.gui.setScreen(new dev.skyglass.hud.GifEditor(null)));
							return 1;
						}))
						.then(ClientCommands.literal("sacks")
								.executes(c -> report(c.getSource(), dev.skyglass.data.StockReport.sacks("")))
								.then(ClientCommands.argument("query", StringArgumentType.greedyString())
										.executes(c -> report(c.getSource(), dev.skyglass.data.StockReport.sacks(StringArgumentType.getString(c, "query"))))))
						.then(ClientCommands.literal("quote")
								.executes(c -> report(c.getSource(), List.of("/sg quote [quantity] <name or ID>")))
								.then(ClientCommands.argument("query", StringArgumentType.greedyString())
										.executes(c -> report(c.getSource(), dev.skyglass.data.PriceReport.quote(StringArgumentType.getString(c, "query"))))))
						.then(ClientCommands.literal("mark")
								.executes(c -> report(c.getSource(), List.of(dev.skyglass.social.People.marks())))
								.then(ClientCommands.argument("player", StringArgumentType.word())
										.suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(c.getSource().getOnlinePlayerNames(), b))
										.executes(c -> report(c.getSource(), List.of(dev.skyglass.social.People.mark(StringArgumentType.getString(c, "player")))))))
						.then(ClientCommands.literal("partyback").executes(c -> report(c.getSource(), List.of(dev.skyglass.social.People.giveBack()))))
						.then(ClientCommands.literal("demo")
								.then(ClientCommands.argument("kind", StringArgumentType.word())
										.suggests((c, b) -> {
											for (String s : new String[]{"storage", "wardrobe", "loadouts", "eqsets", "equipment", "sack", "minion", "bag", "pets", "chat"}) b.suggest(s);
											return b.buildFuture();
										})
										.executes(c -> {
											String kind = StringArgumentType.getString(c, "kind");
											Minecraft mc = c.getSource().getClient();
											mc.execute(() -> {
												if (!DemoScreens.open(kind)) {
													c.getSource().sendFeedback(Component.literal("Unknown demo. Try storage, wardrobe, loadouts, eqsets, equipment, sack or chat."));
												}
											});
											return 1;
										})))
						.then(ClientCommands.literal("ai").executes(c -> { // SkyGlass AI: the chat window (AI Tools, 30.11.2026)
							Minecraft mc = c.getSource().getClient();
							mc.execute(() -> mc.gui.setScreen(new dev.skyglass.ai.AiScreen(null)));
							return 1;
						}))
						.then(ClientCommands.literal("party").executes(c -> { // 6.4: SBO's party finder - look, and ask for a place
							Minecraft mc = c.getSource().getClient();
							mc.execute(() -> mc.gui.setScreen(new dev.skyglass.party.PartyScreen(null)));
							return 1;
						}))
						.then(ClientCommands.literal("photo").executes(c -> { // SkyGlass 7: the world without the HUD
							Minecraft mc = c.getSource().getClient();
							mc.execute(() -> dev.skyglass.photo.Photo.take(mc));
							return 1;
						}))
						.then(ClientCommands.literal("race").executes(c -> { // SkyGlass 7: start and finish of a course of your own
							Minecraft mc = c.getSource().getClient();
							mc.execute(() -> dev.skyglass.race.Ghost.key(mc));
							return 1;
						}).then(ClientCommands.literal("clear").executes(c -> {
							c.getSource().sendFeedback(Component.literal(dev.skyglass.race.Ghost.clear()));
							return 1;
						})))
						.then(ClientCommands.literal("replay").executes(c -> { // SkyGlass 7: how this session went
							Minecraft mc = c.getSource().getClient();
							mc.execute(() -> mc.gui.setScreen(new dev.skyglass.replay.ReplayScreen()));
							return 1;
						}))
						.then(ClientCommands.literal("coach").executes(c -> { // 24.12.2026: what to do next, goals, gear and guides
							Minecraft mc = c.getSource().getClient();
							mc.execute(() -> mc.gui.setScreen(new dev.skyglass.coach.CoachScreen(null)));
							return 1;
						}).then(ClientCommands.argument("words", com.mojang.brigadier.arguments.StringArgumentType.greedyString()).executes(c -> {
							Minecraft mc = c.getSource().getClient();
							String words = com.mojang.brigadier.arguments.StringArgumentType.getString(c, "words");
							mc.execute(() -> mc.gui.setScreen(dev.skyglass.coach.CoachScreen.searching(null, words)));
							return 1;
						})))
						.then(ClientCommands.literal("map").requires(s -> dev.skyglass.Preview.MAP).executes(c -> { // 24.12.2026: all of the island, from above
							Minecraft mc = c.getSource().getClient();
							mc.execute(() -> mc.gui.setScreen(new dev.skyglass.map.MapScreen(null)));
							return 1;
						}))
						.then(ClientCommands.literal("hubmap").executes(c -> { // 6.4: your own picture on the map that hangs in the Hub
							Minecraft mc = c.getSource().getClient();
							mc.execute(() -> mc.gui.setScreen(new dev.skyglass.world.HubMapScreen(null)));
							return 1;
						}).then(ClientCommands.literal("here").executes(c -> { // the wall you look at
							c.getSource().getClient().execute(() -> c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.world.HubMap.take(c.getSource().getClient()))));
							return 1;
						})))
						.then(ClientCommands.literal("hives").executes(c -> { // Galatea: the way to the nearest ready honeyhive
							c.getSource().getClient().execute(() -> c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.foraging.GalateaInfo.routeToHive())));
							return 1;
						}))
						.then(ClientCommands.literal("deep").executes(c -> { // Deep Caverns: down to Rhys and the Dwarven Mines (1.56.2)
							c.getSource().getClient().execute(() -> {
								String r = dev.skyglass.board.BoardReader.island() == dev.skyglass.board.Island.DEEP_CAVERNS ? dev.skyglass.nav.IslandGraph.go("Rhys", 0xFFD76B) : null;
								c.getSource().sendFeedback(Component.literal("[SkyGlass] " + (r != null ? r : "Only in the Deep Caverns.")));
							});
							return 1;
						}))
						.then(ClientCommands.literal("lift").executes(c -> { // Deep Caverns: the way to this layer's Lift Operator (1.56.0)
							c.getSource().getClient().execute(() -> c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.mining.DwarvenHelpers.routeToLift())));
							return 1;
						}))
						.then(ClientCommands.literal("nucleus").executes(c -> { // Crystal Hollows: the way to the next crystal (1.56.0)
							c.getSource().getClient().execute(() -> c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.mining.NucleusHelper.route())));
							return 1;
						}))
						.then(ClientCommands.literal("hideonleaf").executes(c -> { // Galatea / Torrhus: from one hideout spot to the next
							c.getSource().getClient().execute(() -> c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.foraging.ForagingSpots.toggleRoute())));
							return 1;
						}))
						.then(ClientCommands.literal("hideonsun").executes(c -> {
							c.getSource().getClient().execute(() -> c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.foraging.ForagingSpots.toggleRoute())));
							return 1;
						}))
						// /sg debug start | stop | mark <text>: the session recorder (debug/DebugLog) - everything the game sends and what SkyGlass
						// made of it, into config/skyglass/debug/session-<time>.log; /sg debug alone says whether it runs
						// /sg goal <item> | off: what you slay for, shown in the slayer card with its recipe steps (combat/SlayerGoal, 1.57.16)
						// 6.12.2026: /sg goal farming 30 | farming off: your own skill goal on the scoreboard (board/SkillGoal) - the same word, so one command
						.then(ClientCommands.literal("goal")
								.executes(c -> {
									c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.board.SkillGoal.goals("")));
									return 1;
								})
								.then(ClientCommands.argument("item", StringArgumentType.greedyString()).executes(c -> {
									c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.board.SkillGoal.goals(StringArgumentType.getString(c, "item"))));
									return 1;
								})))
						.then(ClientCommands.literal("pearl").then(ClientCommands.literal("exit") // Heavy Pearls: the way out of the Belly of the Beast (1.59.27)
								.executes(c -> {
									c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.events.HeavyPearls.setExit(false)));
									return 1;
								})
								.then(ClientCommands.literal("clear").executes(c -> {
									c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.events.HeavyPearls.setExit(true)));
									return 1;
								}))))
						// 5.5: your own Hypixel API key (developer.hypixel.net): /sg apikey <key>, /sg apikey clear, /sg apikey (how it goes)
						.then(ClientCommands.literal("apikey")
								.executes(c -> {
									c.getSource().sendFeedback(Component.literal("[SkyGlass] Hypixel API: " + dev.skyglass.data.HypixelApi.status()));
									return 1;
								})
								.then(ClientCommands.literal("clear").executes(c -> {
									dev.skyglass.data.HypixelApi.setKey("", s -> c.getSource().sendFeedback(Component.literal("[SkyGlass] " + s)));
									return 1;
								}))
								.then(ClientCommands.argument("key", StringArgumentType.word()).executes(c -> {
									var src = c.getSource();
									dev.skyglass.data.HypixelApi.setKey(StringArgumentType.getString(c, "key"), s -> src.sendFeedback(Component.literal("[SkyGlass] " + s)));
									return 1;
								})))
						.then(ClientCommands.literal("status").executes(c -> { // what SkyGlass reads right now (1.57.19)
							c.getSource().getClient().execute(() -> {
								for (String l : dev.skyglass.debug.Status.lines()) c.getSource().sendFeedback(Component.literal("[SkyGlass] " + l));
							});
							return 1;
						}))
						.then(ClientCommands.literal("perf").executes(c -> { // 27.12.2026: which part of SkyGlass costs how much
							Minecraft mc = c.getSource().getClient();
							mc.execute(() -> {
								for (String l : dev.skyglass.pace.Cost.report(mc.getFps())) c.getSource().sendFeedback(Component.literal("[SkyGlass] " + l));
							});
							return 1;
						}))
						.then(ClientCommands.literal("debug")
								.executes(c -> {
									c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.debug.DebugLog.status()));
									return 1;
								})
								.then(ClientCommands.literal("start").executes(c -> {
									c.getSource().getClient().execute(() -> c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.debug.DebugLog.start())));
									return 1;
								}))
								.then(ClientCommands.literal("stop").executes(c -> {
									c.getSource().getClient().execute(() -> c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.debug.DebugLog.stop("/sg debug stop"))));
									return 1;
								}))
								.then(ClientCommands.literal("mark")
										.executes(c -> {
											c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.debug.DebugLog.mark("mark")));
											return 1;
										})
										.then(ClientCommands.argument("text", StringArgumentType.greedyString()).executes(c -> {
											c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.debug.DebugLog.mark(StringArgumentType.getString(c, "text"))));
											return 1;
										})))
								// 1.56.26: records your own bobber, cast by cast (fishing/HookLog)
								.then(ClientCommands.literal("hook").executes(c -> {
									c.getSource().getClient().execute(() -> c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.fishing.HookLog.toggle())));
									return 1;
								})))
						.then(ClientCommands.literal("dump")
								.then(ClientCommands.literal("nearby").executes(c -> { // what Hypixel builds a place of: entities and rare blocks around you
									c.getSource().getClient().execute(() -> {
										try {
											c.getSource().sendFeedback(Component.literal("[SkyGlass] Entities and blocks around you written to " + Dump.nearby()));
										} catch (Exception e) {
											c.getSource().sendFeedback(Component.literal("[SkyGlass] Could not write the dump: " + e.getMessage()));
										}
									});
									return 1;
								})))
						.then(ClientCommands.literal("board")
								.then(ClientCommands.literal("dump").executes(c -> {
									c.getSource().getClient().execute(() -> {
										try {
											java.nio.file.Path dir = GlassConfig.dir().resolve("dumps");
											java.nio.file.Files.createDirectories(dir);
											java.nio.file.Path f = dir.resolve("scoreboard-" + java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".txt");
											java.nio.file.Files.writeString(f, dev.skyglass.board.BoardReader.dump());
											c.getSource().sendFeedback(Component.literal("[SkyGlass] Scoreboard and tab list written to " + f));
										} catch (Exception e) {
											c.getSource().sendFeedback(Component.literal("[SkyGlass] Could not write the dump: " + e.getMessage()));
										}
									});
									return 1;
								}))
								.then(ClientCommands.literal("demo")
										.then(ClientCommands.argument("kind", StringArgumentType.word())
												.suggests((c, b) -> {
													for (String s : dev.skyglass.board.BoardDemo.KINDS) b.suggest(s);
													return b.buildFuture();
												})
												.executes(c -> {
													String kind = StringArgumentType.getString(c, "kind");
													c.getSource().getClient().execute(() -> {
														try {
															dev.skyglass.board.BoardDemo.set(kind);
															c.getSource().sendFeedback(Component.literal(kind.equals("off") ? "[SkyGlass] Board demo off." : "[SkyGlass] Board demo: " + kind + " (/skyglass board demo off to stop)"));
														} catch (IllegalArgumentException e) {
															c.getSource().sendFeedback(Component.literal("Unknown demo. Try hub, mines, rift, garden, dungeon or off."));
														}
													});
													return 1;
												}))))
						.then(ClientCommands.literal("board")
								.then(ClientCommands.literal("reset").executes(c -> {
									dev.skyglass.board.BoardTracker.resetSession();
									c.getSource().sendFeedback(Component.literal("[SkyGlass] Board session counters reset."));
									return 1;
								}))
								.then(ClientCommands.literal("hotm")
										.then(ClientCommands.argument("tier", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 10))
												.executes(c -> setHotm(c, 0))
												.then(ClientCommands.argument("percent", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(0, 100))
														.executes(c -> setHotm(c, com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(c, "percent"))))))
								.then(ClientCommands.literal("slayer")
										.then(ClientCommands.argument("type", StringArgumentType.word())
												.suggests((c, b) -> {
													for (String s : new String[] {"zombie", "spider", "wolf", "enderman", "blaze", "vampire"}) b.suggest(s);
													return b.buildFuture();
												})
												.then(ClientCommands.argument("xp", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(0))
														.executes(c -> {
															dev.skyglass.board.SlayerCalc.Type t = dev.skyglass.board.SlayerCalc.typeOf(StringArgumentType.getString(c, "type"));
															if (t == null) {
																c.getSource().sendFeedback(Component.literal("[SkyGlass] Unknown slayer. Use zombie, spider, wolf, enderman, blaze or vampire."));
																return 0;
															}
															double xp = com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(c, "xp");
															dev.skyglass.board.BoardTracker.slayer.setKnownXp(t, xp);
															c.getSource().sendFeedback(Component.literal("[SkyGlass] " + t.boss + " slayer XP set to " + Math.round(xp) + " (LVL " + t.levelFor(xp) + ")."));
															return 1;
														})))))
						.then(gotoCommand())
						.then(ClientCommands.literal("wp")
								.executes(c -> openWaypoints(c.getSource().getClient()))
								.then(ClientCommands.literal("add").then(ClientCommands.argument("name", StringArgumentType.greedyString()).executes(c -> {
									Minecraft mc = c.getSource().getClient();
									String name = StringArgumentType.getString(c, "name");
									var p = mc.player.blockPosition();
									dev.skyglass.nav.Waypoints.add(name, p.getX(), p.getY(), p.getZ());
									c.getSource().sendFeedback(Component.literal("[SkyGlass] Waypoint \"" + name + "\" at " + p.getX() + " " + p.getY() + " " + p.getZ()));
									return 1;
								})))
								.then(ClientCommands.literal("del").then(ClientCommands.argument("name", StringArgumentType.greedyString()).executes(c -> {
									String name = StringArgumentType.getString(c, "name");
									c.getSource().sendFeedback(Component.literal(dev.skyglass.nav.Waypoints.remove(name) ? "[SkyGlass] Waypoint removed." : "[SkyGlass] No waypoint \"" + name + "\"."));
									return 1;
								})))
								.then(ClientCommands.literal("go").then(ClientCommands.argument("name", StringArgumentType.greedyString()).executes(c -> {
									var w = dev.skyglass.nav.Waypoints.find(StringArgumentType.getString(c, "name"));
									if (w == null) {
										c.getSource().sendFeedback(Component.literal("[SkyGlass] No such waypoint."));
										return 0;
									}
									dev.skyglass.nav.Navigator.go(new dev.skyglass.nav.Navigator.Target(w.name(), new net.minecraft.world.phys.Vec3(w.x() + 0.5, w.y(), w.z() + 0.5), GlassConfig.get().accent, 1.5, false));
									c.getSource().sendFeedback(Component.literal("[SkyGlass] Showing the way to " + w.name() + "."));
									return 1;
								})))
								.then(ClientCommands.literal("list").executes(c -> {
									var all = dev.skyglass.nav.Waypoints.all();
									if (all.isEmpty()) c.getSource().sendFeedback(Component.literal("[SkyGlass] No waypoints. /skyglass wp add <name> saves where you stand."));
									for (var w : all) c.getSource().sendFeedback(Component.literal("[SkyGlass] " + w.name() + " - " + w.island() + " " + w.x() + " " + w.y() + " " + w.z()));
									return 1;
								})))
						.then(ClientCommands.literal("route") // AI 15: the route loaded from a SkyGlass AI answer ("Load route" under it)
								.executes(c -> openWaypoints(c.getSource().getClient()))
								.then(ClientCommands.literal("stop").executes(c -> {
									boolean was = dev.skyglass.nav.Route.active();
									dev.skyglass.nav.Route.stop();
									c.getSource().sendFeedback(Component.literal(was ? "[SkyGlass] Route stopped." : "[SkyGlass] No route loaded."));
									return 1;
								}))
								.then(ClientCommands.literal("next").executes(c -> {
									dev.skyglass.nav.Route.skip(1);
									c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.nav.Route.status()));
									return 1;
								}))
								.then(ClientCommands.literal("back").executes(c -> {
									dev.skyglass.nav.Route.skip(-1);
									c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.nav.Route.status()));
									return 1;
								}))
								.then(ClientCommands.literal("here").executes(c -> { // no island named in the answer: this one is the route's
									dev.skyglass.nav.Route.bindHere();
									c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.nav.Route.status()));
									return 1;
								})))
						.then(ClientCommands.literal("profit").then(ClientCommands.literal("reset").executes(c -> {
							dev.skyglass.track.Tracker.reset();
							c.getSource().sendFeedback(Component.literal("[SkyGlass] Profit cards: a new session. The numbers of all time stay (/sg profit reset all)."));
							return 1;
						}).then(ClientCommands.literal("all").executes(c -> {
							dev.skyglass.track.Tracker.resetAll();
							c.getSource().sendFeedback(Component.literal("[SkyGlass] Profit cards: the session and the numbers of all time are cleared."));
							return 1;
						}))).then(ClientCommands.literal("alltime").executes(c -> {
							GlassConfig.get().trackerAllTime = true;
							GlassConfig.save();
							c.getSource().sendFeedback(Component.literal("[SkyGlass] The profit cards show all time now."));
							return 1;
						})).then(ClientCommands.literal("session").executes(c -> {
							GlassConfig.get().trackerAllTime = false;
							GlassConfig.save();
							c.getSource().sendFeedback(Component.literal("[SkyGlass] The profit cards show this session now."));
							return 1;
						})))
						.then(ClientCommands.literal("hud").executes(c -> {
							Minecraft mc = c.getSource().getClient();
							mc.execute(() -> mc.gui.setScreen(new dev.skyglass.hud.HudEditorScreen(null)));
							return 1;
						}))
						.then(ClientCommands.literal("greenhouse").executes(c -> {
							Minecraft mc = c.getSource().getClient();
							mc.execute(() -> mc.gui.setScreen(dev.skyglass.garden.Greenhouse.screen(null)));
							return 1;
						}))
						.then(ClientCommands.literal("reputation").executes(c -> {
							Minecraft mc = c.getSource().getClient();
							mc.execute(() -> mc.gui.setScreen(new dev.skyglass.board.CrimsonReputationScreen(null)));
							return 1;
						}))
						.then(ClientCommands.literal("souls").executes(c -> {
							c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.nav.FairySouls.toggle()));
							return 1;
						}).then(ClientCommands.literal("reset").executes(c -> { // 20.12.2026: as SkyHanni's /shsoulsreset and /shsoulsfoundall
							c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.nav.FairySouls.reset()));
							return 1;
						})).then(ClientCommands.literal("foundall").executes(c -> {
							c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.nav.FairySouls.foundAll()));
							return 1;
						})))
						.then(ClientCommands.literal("rift")
								.executes(c -> report(c.getSource(), dev.skyglass.rift.RiftRun.report()))
								.then(ClientCommands.literal("path")
										.executes(c -> {
											Minecraft mc = c.getSource().getClient();
											mc.execute(() -> mc.gui.setScreen(new dev.skyglass.rift.RiftCompassScreen(null)));
											return 1;
										})
										.then(ClientCommands.argument("target", StringArgumentType.word())
												.suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
														List.of("terminal", "effigy", "metal", "berberis", "orb", "puff", "blob", "buttons", "race", "stop"), b))
												.executes(c -> report(c.getSource(), List.of(dev.skyglass.rift.RiftPath.start(
														StringArgumentType.getString(c, "target")))))))
								.then(ClientCommands.literal("storage").executes(c -> {
									Minecraft mc = c.getSource().getClient();
									mc.execute(() -> mc.gui.setScreen(new dev.skyglass.rift.RiftLibrary(null, 2)));
									return 1;
								}))
								.then(ClientCommands.literal("inventory").executes(c -> {
									Minecraft mc = c.getSource().getClient();
									mc.execute(() -> mc.gui.setScreen(new dev.skyglass.rift.RiftLibrary(null, 1)));
									return 1;
								}))
								.then(ClientCommands.literal("weight").executes(c -> {
									Minecraft mc = c.getSource().getClient();
									mc.execute(() -> mc.gui.setScreen(new dev.skyglass.rift.RiftLibrary(null, 3)));
									return 1;
								}))
								.then(ClientCommands.literal("gallery").executes(c -> {
									Minecraft mc = c.getSource().getClient();
									mc.execute(() -> mc.gui.setScreen(new dev.skyglass.rift.GalleryScreen(null)));
									return 1;
								}))
								.then(ClientCommands.literal("reset").executes(c -> {
									dev.skyglass.events.RiftTime.reset();
									return report(c.getSource(), List.of("Rift visit reset. Enigma Soul history kept."));
								})))
						.then(ClientCommands.literal("enigma")
								.then(ClientCommands.literal("areas").executes(c -> report(c.getSource(), dev.skyglass.nav.EnigmaSouls.byArea())))
								.then(ClientCommands.literal("find").then(ClientCommands.argument("name", StringArgumentType.greedyString())
										.executes(c -> report(c.getSource(), List.of(dev.skyglass.nav.EnigmaSouls.find(StringArgumentType.getString(c, "name"))))))) // 3.2: the Rift's Enigma Souls - show and guide, like /sg souls
								.executes(c -> {
									c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.nav.EnigmaSouls.toggle()));
									return 1;
								})
								.then(ClientCommands.literal("reset").executes(c -> {
									c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.nav.EnigmaSouls.reset()));
									return 1;
								})))
						.then(ClientCommands.literal("shards") // 6.12.2026: the owner's shard export (answers "only in your own build" elsewhere)
								.then(ClientCommands.literal("export")
										.executes(c -> {
											c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.foraging.ShardExport.start()));
											return 1;
										})
										.then(ClientCommands.literal("stop").executes(c -> {
											c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.foraging.ShardExport.stop()));
											return 1;
										}))))
						.then(ClientCommands.literal("relics") // 6.12.2026: the Spider's Den's relics - show and guide, like /sg enigma
								.executes(c -> {
									c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.nav.Relics.toggle()));
									return 1;
								})
								.then(ClientCommands.literal("reset").executes(c -> {
									c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.nav.Relics.reset()));
									return 1;
								})))
						.then(ClientCommands.literal("diana") // 3.2: Diana's ritual (events/Diana)
								.then(ClientCommands.literal("share").executes(c -> {
									c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.events.Diana.share()));
									return 1;
								}))
								.then(ClientCommands.literal("warp").executes(c -> {
									c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.events.Diana.warp()));
									return 1;
								}))
								.then(ClientCommands.literal("party").executes(c -> {
									c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.events.Diana.partyStats()));
									return 1;
								}))
								.then(ClientCommands.literal("stats").executes(c -> {
									for (String l : dev.skyglass.events.Diana.stats()) c.getSource().sendFeedback(Component.literal("[SkyGlass] " + l));
									return 1;
								}))
								.then(ClientCommands.literal("events").executes(c -> {
									for (String l : dev.skyglass.events.Diana.events()) c.getSource().sendFeedback(Component.literal("[SkyGlass] " + l));
									return 1;
								}))
								.then(ClientCommands.literal("guide").executes(c -> {
									for (String l : dev.skyglass.events.DianaFacts.GUIDE) c.getSource().sendFeedback(Component.literal("[SkyGlass] " + l));
									return 1;
								}))
								.then(ClientCommands.literal("chances")
										.executes(c -> {
											for (String l : dev.skyglass.events.DianaFacts.chances(dev.skyglass.events.Diana.bestMf(), 0)) c.getSource().sendFeedback(Component.literal("[SkyGlass] " + l));
											return 1;
										})
										.then(ClientCommands.argument("magicfind", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 2000))
												.executes(c -> {
													for (String l : dev.skyglass.events.DianaFacts.chances(com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "magicfind"), 0))
														c.getSource().sendFeedback(Component.literal("[SkyGlass] " + l));
													return 1;
												})
												.then(ClientCommands.argument("tracking", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 500)).executes(c -> {
													for (String l : dev.skyglass.events.DianaFacts.chances(com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "magicfind"),
															com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "tracking"))) c.getSource().sendFeedback(Component.literal("[SkyGlass] " + l));
													return 1;
												}))))
								.then(ClientCommands.literal("clear").executes(c -> { // 3.10: the waypoints of shared mobs go now
									c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.events.DianaParty.clearShared()));
									return 1;
								}))
								.then(ClientCommands.literal("hp").executes(c -> { // 3.4: the rare mob's health to the party
									c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.events.DianaParty.health()));
									return 1;
								}))
								.then(ClientCommands.literal("who").executes(c -> { // 3.4: who in the party dug out what, and your loot shares
									for (String l : dev.skyglass.events.DianaParty.overview()) c.getSource().sendFeedback(Component.literal("[SkyGlass] " + l));
									return 1;
								}))
								.then(ClientCommands.literal("profile") // 3.4: a SkyGlass user's Diana numbers, role and gear
										.executes(c -> openProfile(c.getSource().getClient(), c.getSource().getClient().getUser().getName()))
										.then(ClientCommands.argument("name", com.mojang.brigadier.arguments.StringArgumentType.word())
												.suggests((c, b) -> {
													var conn = c.getSource().getClient().getConnection();
													if (conn != null) for (var pi : conn.getOnlinePlayers()) if (pi.getProfile().id().version() == 4) b.suggest(pi.getProfile().name());
													return b.buildFuture();
												})
												.executes(c -> openProfile(c.getSource().getClient(), com.mojang.brigadier.arguments.StringArgumentType.getString(c, "name")))))
								.then(ClientCommands.literal("record").executes(c -> {
									c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.events.DianaScan.toggleRecording()));
									return 1;
								}))
								.then(ClientCommands.literal("reset")
										.executes(c -> {
											c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.events.Diana.reset()));
											return 1;
										})
										.then(ClientCommands.literal("card").executes(c -> { // the tracker and the play time start at zero
											c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.events.Diana.resetCard()));
											return 1;
						}))
						.then(ClientCommands.literal("crown").executes(c -> {
							c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.events.Diana.resetCrown()));
							return 1;
						}))))
						.then(ClientCommands.literal("roles").executes(c -> { // 3.4: your role, Chroma, and the owner's list
							Minecraft mc = c.getSource().getClient();
							mc.execute(() -> mc.gui.setScreen(new dev.skyglass.roles.RolesScreen(null, dev.skyglass.roles.RolesScreen.ROLE)));
							return 1;
						}))
						.then(ClientCommands.literal("chroma").executes(c -> {
							Minecraft mc = c.getSource().getClient();
							mc.execute(() -> mc.gui.setScreen(new dev.skyglass.roles.RolesScreen(null, dev.skyglass.roles.RolesScreen.NAME)));
							return 1;
						}))
						.then(ClientCommands.literal("eggs").executes(c -> { // 3.2: the places Hoppity's eggs can lie at on this island
							c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.events.EggSpots.toggle()));
							return 1;
						}))
						.then(ClientCommands.literal("rule") // 3.2: your own chat rules (chat/ChatRules)
								.then(ClientCommands.literal("list").executes(c -> {
									var rules = dev.skyglass.chat.ChatRules.rules();
									if (rules.isEmpty()) c.getSource().sendFeedback(Component.literal("[SkyGlass] No chat rules. /sg rule hide <text> | title <text> | sound <text> | replace <text> => <new>"));
									for (int i = 0; i < rules.size(); i++) c.getSource().sendFeedback(Component.literal("[SkyGlass] " + (i + 1) + ". " + dev.skyglass.chat.ChatRules.describe(rules.get(i))));
									return 1;
								}))
								.then(ClientCommands.literal("del").then(ClientCommands.argument("number", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1)).executes(c -> {
									c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.chat.ChatRules.remove(com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "number"))));
									return 1;
								})))
								.then(ClientCommands.argument("what", StringArgumentType.word())
										.suggests((c, b) -> {
											for (String s : new String[]{"hide", "gray", "title", "actionbar", "sound", "replace"}) b.suggest(s);
											return b.buildFuture();
										})
										.then(ClientCommands.argument("text", StringArgumentType.greedyString()).executes(c -> {
											c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.chat.ChatRules.add(StringArgumentType.getString(c, "what"), StringArgumentType.getString(c, "text"))));
											return 1;
										}))))
						.then(ClientCommands.literal("pests").executes(c -> {
							c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.nav.GardenPests.guide()));
							return 1;
						}))
						.then(ClientCommands.literal("area").then(ClientCommands.argument("name", StringArgumentType.greedyString()).executes(c -> {
							c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.nav.Areas.guideTo(StringArgumentType.getString(c, "name"))));
							return 1;
						})))
						.then(ClientCommands.literal("ch").executes(c -> {
							c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.mining.HollowsStructures.list()));
							return 1;
						}).then(ClientCommands.argument("structure", StringArgumentType.greedyString()).executes(c -> {
							c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.mining.HollowsMap.guide(StringArgumentType.getString(c, "structure"))));
							return 1;
						})))
						.then(ClientCommands.literal("shafting").executes(c -> { // 1.1.2027: gemstones only, mineshafts or their corpses - what pays best
							for (String l : dev.skyglass.mining.ShaftLog.lines()) c.getSource().sendFeedback(Component.literal("[SkyGlass] " + l));
							return 1;
						}))
						.then(ClientCommands.literal("mineshafts").executes(c -> { // 15.12.2026: how often each Glacite Mineshaft came
							for (String l : dev.skyglass.mining.ShaftStats.lines()) c.getSource().sendFeedback(Component.literal("[SkyGlass] " + l));
							return 1;
						}))
						.then(ClientCommands.literal("comm").executes(c -> {
							c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.mining.CommissionGuide.toggle()));
							return 1;
						}))
						.then(ClientCommands.literal("clear").executes(c -> {
							PageStore.get().clear();
							c.getSource().sendFeedback(Component.literal("[SkyGlass] Page cache cleared."));
							return 1;
						}))
						.then(ClientCommands.literal("reload").executes(c -> {
							GlassConfig.load();
							c.getSource().sendFeedback(Component.literal("[SkyGlass] Config reloaded."));
							return 1;
						}))
						.then(ClientCommands.literal("ghosts").then(ClientCommands.literal("reset").executes(c -> {
							dev.skyglass.combat.Ghosts.reset();
							c.getSource().sendFeedback(Component.literal("[SkyGlass] Ghost session reset (all-time numbers stay)."));
							return 1;
						})))
						.then(ClientCommands.literal("discord") // 11.12.2026: the Discord status's own text and application
								.then(ClientCommands.argument("what", com.mojang.brigadier.arguments.StringArgumentType.word())
										.executes(c -> {
											c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.hud.DiscordStatus.command(
													com.mojang.brigadier.arguments.StringArgumentType.getString(c, "what").toLowerCase(java.util.Locale.ROOT), "")));
											return 1;
										})
										.then(ClientCommands.argument("rest", com.mojang.brigadier.arguments.StringArgumentType.greedyString()).executes(c -> {
											c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.hud.DiscordStatus.command(
													com.mojang.brigadier.arguments.StringArgumentType.getString(c, "what").toLowerCase(java.util.Locale.ROOT),
													com.mojang.brigadier.arguments.StringArgumentType.getString(c, "rest"))));
											return 1;
										}))))
						.then(ClientCommands.literal("music") // 11.12.2026: the "Now playing" card's buttons
								.then(ClientCommands.argument("what", com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c -> {
									String said = dev.skyglass.hud.NowPlaying.command(com.mojang.brigadier.arguments.StringArgumentType.getString(c, "what").toLowerCase(java.util.Locale.ROOT));
									if (said != null) c.getSource().sendFeedback(Component.literal("[SkyGlass] " + said));
									return 1;
								})))
						.then(ClientCommands.literal("dashboard").executes(c -> {
							Minecraft mc = c.getSource().getClient();
							mc.execute(() -> mc.gui.setScreen(new dev.skyglass.planner.DashboardScreen(null)));
							return 1;
						}))
						// /sg items [name]: the item list with recipes
						.then(ClientCommands.literal("find") // 6.12.2026: the item finder - your items by skill; a click opens their place
								.executes(c -> openFinder(c.getSource().getClient(), ""))
								.then(ClientCommands.literal("stop").executes(c -> {
									dev.skyglass.finder.ItemFinder.stop();
									c.getSource().sendFeedback(Component.literal("[SkyGlass] Not looking for an item any more."));
									return 1;
								}))
								.then(ClientCommands.argument("name", StringArgumentType.greedyString())
										.executes(c -> openFinder(c.getSource().getClient(), StringArgumentType.getString(c, "name")))))
						// /sg npc [name]: every NPC with its place; with a name the way there at once
						.then(ClientCommands.literal("npc")
								.executes(c -> openNpcs(c.getSource().getClient()))
								.then(ClientCommands.argument("name", StringArgumentType.greedyString())
										.suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(dev.skyglass.nav.Npcs.all().stream().map(dev.skyglass.nav.Npcs.Npc::name).distinct(), b))
										.executes(c -> {
											String name = StringArgumentType.getString(c, "name");
											dev.skyglass.nav.Npcs.Npc n = dev.skyglass.nav.Npcs.find(name);
											String said = n == null ? "No NPC \"" + name + "\" is known. /sg npc shows them all." : dev.skyglass.nav.Npcs.go(n);
											if (said != null) c.getSource().sendFeedback(Component.literal("[SkyGlass] " + said));
											return 1;
										})))
						.then(ClientCommands.literal("recipes") // every SkyBlock item with its recipe (the old item list)
								.executes(c -> openRecipes(c.getSource().getClient(), ""))
								.then(ClientCommands.argument("name", StringArgumentType.greedyString())
										.executes(c -> openRecipes(c.getSource().getClient(), StringArgumentType.getString(c, "name")))))
						.then(ClientCommands.literal("items")
								.executes(c -> openItems(c.getSource().getClient(), ""))
								.then(ClientCommands.argument("name", StringArgumentType.greedyString())
										.executes(c -> openItems(c.getSource().getClient(), StringArgumentType.getString(c, "name")))))
						// /sg alias d warp dungeon_hub · /sg unalias d · /sg bind j warp hub · /sg unbind warp hub · /sg binds
						.then(ClientCommands.literal("alias")
								.executes(c -> {
									List<String> a = dev.skyglass.chat.Aliases.list();
									c.getSource().sendFeedback(Component.literal(a.isEmpty() ? "[SkyGlass] No short commands yet. Try /sg alias d warp dungeon_hub" : "[SkyGlass] " + String.join("  |  ", a)));
									return 1;
								})
								.then(ClientCommands.argument("short", StringArgumentType.word())
										.then(ClientCommands.argument("command", StringArgumentType.greedyString()).executes(c -> {
											String s = StringArgumentType.getString(c, "short"), cmd = StringArgumentType.getString(c, "command");
											String why = dev.skyglass.chat.Aliases.set(s, cmd);
											c.getSource().sendFeedback(Component.literal(why != null ? "[SkyGlass] " + why : "[SkyGlass] /" + s + " now sends /" + cmd.replaceFirst("^/", "")));
											return why == null ? 1 : 0;
										}))))
						.then(ClientCommands.literal("unalias").then(ClientCommands.argument("short", StringArgumentType.word()).executes(c -> {
							String s = StringArgumentType.getString(c, "short");
							c.getSource().sendFeedback(Component.literal(dev.skyglass.chat.Aliases.remove(s) ? "[SkyGlass] /" + s + " is gone." : "[SkyGlass] There is no /" + s + "."));
							return 1;
						})))
						.then(ClientCommands.literal("bind").then(ClientCommands.argument("key", StringArgumentType.word())
								.then(ClientCommands.argument("command", StringArgumentType.greedyString()).executes(c -> {
									String k = StringArgumentType.getString(c, "key"), cmd = StringArgumentType.getString(c, "command");
									int code = dev.skyglass.chat.Aliases.bind(k, cmd);
									c.getSource().sendFeedback(Component.literal(code < 0 ? "[SkyGlass] No key called " + k + " (try j, f6, keypad.1)." : "[SkyGlass] " + k.toUpperCase(java.util.Locale.ROOT) + " now sends /" + cmd.replaceFirst("^/", "") + " (when no menu is open)."));
									return code < 0 ? 0 : 1;
								}))))
						.then(ClientCommands.literal("unbind").then(ClientCommands.argument("command", StringArgumentType.greedyString()).executes(c -> {
							String cmd = StringArgumentType.getString(c, "command");
							c.getSource().sendFeedback(Component.literal(dev.skyglass.chat.Aliases.unbind(cmd) ? "[SkyGlass] No key sends /" + cmd.replaceFirst("^/", "") + " now." : "[SkyGlass] No key was set for that command."));
							return 1;
						})))
						.then(ClientCommands.literal("binds").executes(c -> {
							List<String> b = dev.skyglass.chat.Aliases.binds();
							c.getSource().sendFeedback(Component.literal(b.isEmpty() ? "[SkyGlass] No command keys." : "[SkyGlass] " + String.join("  |  ", b)));
							return 1;
						}))
						// 5.2: /sg calc 1.2m*3 - the sum (k / m / b, brackets, commas ignored)
						.then(ClientCommands.literal("calc").then(ClientCommands.argument("sum", StringArgumentType.greedyString()).executes(c -> {
							String sum = StringArgumentType.getString(c, "sum"), v = dev.skyglass.gui.SignHelper.calc(sum);
							c.getSource().sendFeedback(Component.literal("[SkyGlass] " + (v == null ? "That is no sum I can work out: " + sum : sum + " = " + v)));
							return v == null ? 0 : 1;
						})))
						// 5.2: /sg farm 5000 wheat - worth, time at your rate, milestone; /sg farm 1h wheat - what an hour brings
						.then(ClientCommands.literal("farm")
								.executes(c -> {
									c.getSource().sendFeedback(Component.literal("[SkyGlass] Try /sg farm 5000 wheat, /sg farm 1h wheat or /sg farm today (week, month, all)."));
									return 1;
								})
								.then(ClientCommands.argument("amount", StringArgumentType.word())
										.executes(c -> { // 6.12.2026: what you farmed - today, week, month, all; ranks: Elite's leaderboards
											if (StringArgumentType.getString(c, "amount").equalsIgnoreCase("ranks")) {
												net.minecraft.client.gui.screens.Screen ranks = dev.skyglass.garden.RanksScreen.of(null);
												if (ranks == null) c.getSource().sendFeedback(Component.literal("[SkyGlass] The leaderboards are not in this edition: Elite has to allow it first."));
												else Minecraft.getInstance().execute(() -> Minecraft.getInstance().gui.setScreen(ranks));
												return ranks == null ? 0 : 1;
											}
											String days = dev.skyglass.garden.FarmLog.answer(StringArgumentType.getString(c, "amount"));
											c.getSource().sendFeedback(Component.literal("[SkyGlass] " + (days == null ? "Try /sg farm 5000 wheat or /sg farm today (week, month, all)." : days)));
											return days == null ? 0 : 1;
										})
										.then(ClientCommands.argument("crop", StringArgumentType.greedyString()).executes(c -> {
											c.getSource().sendFeedback(Component.literal("[SkyGlass] " + dev.skyglass.garden.FarmCalc.answer(
													StringArgumentType.getString(c, "amount"), StringArgumentType.getString(c, "crop"))));
											return 1;
										}))))
						// /sg remind 20m Compost: a title after the time (the answer is the command's own, the reminder itself is no chat line)
						.then(ClientCommands.literal("remind")
								.executes(c -> {
									List<String> w = dev.skyglass.events.Reminders.list();
									c.getSource().sendFeedback(Component.literal(w.isEmpty() ? "[SkyGlass] No reminders. Try /sg remind 20m Compost" : "[SkyGlass] Waiting: " + String.join("  |  ", w)));
									return 1;
								})
								.then(ClientCommands.argument("time", StringArgumentType.word())
										.then(ClientCommands.argument("text", StringArgumentType.greedyString()).executes(c -> {
											long ms = dev.skyglass.events.Reminders.parse(StringArgumentType.getString(c, "time"));
											if (ms < 0) {
												c.getSource().sendFeedback(Component.literal("[SkyGlass] Times look like 90s, 20m, 1h or 1h30m (up to a day)."));
												return 0;
											}
											String text = StringArgumentType.getString(c, "text");
											dev.skyglass.events.Reminders.add(ms, text);
											c.getSource().sendFeedback(Component.literal("[SkyGlass] I will remind you in " + dev.skyglass.events.Reminders.left(ms) + ": " + text));
											return 1;
										})))));
			// /sg: the short form of every /skyglass command
			// 3.8: the chat between SkyGlass users - /sgc <text>
			// 5.2 (phase 11): the party in short - /pt transfer, /pw warp, /pk kick, /pp promote
			for (String[] p : new String[][] {{"pt", "p transfer "}, {"pk", "p kick "}, {"pp", "p promote "}}) {
				dispatcher.register(ClientCommands.literal(p[0]).then(ClientCommands.argument("player", StringArgumentType.word())
						.suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(partyFirst(c.getSource().getOnlinePlayerNames()), b))
						.executes(c -> {
							Minecraft mc = c.getSource().getClient();
							if (mc.player != null) mc.player.connection.sendCommand(p[1] + StringArgumentType.getString(c, "player"));
							return 1;
						})));
			}
			// 19.12.2026: /pw warp, /pko kick the offline members, /pd disband (as SkyHanni's short party commands)
			for (String[] p : new String[][] {{"pw", "p warp"}, {"pko", "p kickoffline"}, {"pd", "p disband"}}) {
				dispatcher.register(ClientCommands.literal(p[0]).executes(c -> {
					Minecraft mc = c.getSource().getClient();
					if (mc.player != null) mc.player.connection.sendCommand(p[1]);
					return 1;
				}));
			}
			dispatcher.register(ClientCommands.literal("sgc").then(ClientCommands.argument("text", com.mojang.brigadier.arguments.StringArgumentType.greedyString()).executes(c -> {
				String answer = dev.skyglass.roles.Irc.send(com.mojang.brigadier.arguments.StringArgumentType.getString(c, "text"));
				if (!answer.isEmpty()) c.getSource().sendFeedback(Component.literal("[SkyGlass] " + answer));
				return 1;
			})));
			dispatcher.register(ClientCommands.literal("sg").executes(c -> {
				Minecraft mc = c.getSource().getClient();
				mc.execute(() -> mc.gui.setScreen(new SettingsScreen(null)));
				return 1;
			}).redirect(root));
		});
	}

	/** The party you are in first (learnt from the chat, without you), then the rest of the lobby: what /pk, /pt and /pp take. */
	static java.util.List<String> partyFirst(java.util.Collection<String> online) {
		Minecraft mc = Minecraft.getInstance();
		String me = mc.player == null ? "" : mc.player.getGameProfile().name();
		java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>(new java.util.TreeSet<>(dev.skyglass.social.People.party()));
		out.addAll(online);
		out.remove(me);
		return new java.util.ArrayList<>(out);
	}

	/** {@code /sg goto}: to a point ("12 70 -30", the [Go] button in the chat), to an ore or gemstone of the Glacite Tunnels ("jade"), or stop. */
	static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource> gotoCommand() {
		return ClientCommands.literal("goto")
				.then(ClientCommands.literal("stop").executes(c -> {
					dev.skyglass.mining.TunnelOres.stop();
					dev.skyglass.nav.Npcs.stop();
					dev.skyglass.nav.Navigator.stop();
					c.getSource().sendFeedback(Component.literal("[SkyGlass] Navigation stopped."));
					return 1;
				}))
				.then(ClientCommands.argument("x", com.mojang.brigadier.arguments.IntegerArgumentType.integer())
						.then(ClientCommands.argument("y", com.mojang.brigadier.arguments.IntegerArgumentType.integer())
								.then(ClientCommands.argument("z", com.mojang.brigadier.arguments.IntegerArgumentType.integer())
										.executes(c -> {
											int x = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "x");
											int y = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "y");
											int z = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "z");
											dev.skyglass.mining.TunnelOres.stop();
											dev.skyglass.nav.Npcs.stop();
											dev.skyglass.nav.Navigator.go(new dev.skyglass.nav.Navigator.Target(x + " " + y + " " + z, new net.minecraft.world.phys.Vec3(x + 0.5, y, z + 0.5), GlassConfig.get().accent, 1.5, false));
											c.getSource().sendFeedback(Component.literal("[SkyGlass] Showing the way to " + x + " " + y + " " + z + "  (/skyglass goto stop)"));
											return 1;
										}))))
				// after the point: three numbers are one, everything else is a name
				.then(ClientCommands.argument("ore", StringArgumentType.greedyString())
						.suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(dev.skyglass.mining.TunnelOres.suggestions(), b))
						.executes(c -> {
							c.getSource().sendFeedback(Component.literal("[SkyGlass] ").append(dev.skyglass.mining.TunnelOres.go(StringArgumentType.getString(c, "ore"))));
							return 1;
						}));
	}

	private static int openWaypoints(Minecraft mc) {
		mc.execute(() -> mc.gui.setScreen(new dev.skyglass.nav.RouteScreen(null)));
		return 1;
	}

	private static int openProfile(Minecraft mc, String name) {
		mc.execute(() -> mc.gui.setScreen(new dev.skyglass.events.DianaProfileScreen(null, name)));
		return 1;
	}

	private static int openNpcs(Minecraft mc) {
		mc.execute(() -> mc.gui.setScreen(new dev.skyglass.nav.NpcScreen(null, "")));
		return 1;
	}

	private static int openFinder(Minecraft mc, String name) {
		mc.execute(() -> mc.gui.setScreen(new dev.skyglass.finder.ItemFinderScreen(null, name)));
		return 1;
	}

	/** 6.12.2026: /sg items is the item list of what you own (the dashboard); every SkyBlock item with its recipe is /sg recipes. */
	private static int openItems(Minecraft mc, String name) {
		return openFinder(mc, name);
	}

	private static int openRecipes(Minecraft mc, String name) {
		mc.execute(() -> mc.gui.setScreen(new dev.skyglass.inventory.ItemBrowserScreen(null, name)));
		return 1;
	}

	private static int setHotm(com.mojang.brigadier.context.CommandContext<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource> c, double percent) {
		int tier = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "tier");
		double xp = dev.skyglass.board.HotmCalc.totalFor(tier, percent / 100.0);
		dev.skyglass.board.BoardTracker.setHotm(xp, "manual");
		c.getSource().sendFeedback(Component.literal("[SkyGlass] Heart of the Mountain set to tier " + tier + ", " + Math.round(percent) + "% to the next (open /hotm once to let the menu correct it)."));
		return 1;
	}
}
