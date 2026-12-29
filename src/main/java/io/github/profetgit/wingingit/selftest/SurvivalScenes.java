package io.github.profetgit.wingingit.selftest;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.profetgit.wingingit.Config;
import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.client.ClientSky;
import io.github.profetgit.wingingit.client.Hint;
import io.github.profetgit.wingingit.client.LandingCard;
import io.github.profetgit.wingingit.client.WingingItClient;
import io.github.profetgit.wingingit.flight.Glide;
import io.github.profetgit.wingingit.flight.GlideServer;
import io.github.profetgit.wingingit.flight.Trip;
import io.github.profetgit.wingingit.item.GliderItem;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
//? if >=1.20.5 {
import net.minecraft.core.component.DataComponents;
//?}
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
//? if >=1.21 {
import net.minecraft.world.item.crafting.CraftingInput;
//?}
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;

/** Recipe, dyes, wear, mending, hint, advancements, being hit. */
final class SurvivalScenes {
    private SurvivalScenes() {}

    private static int count, swung, wearAt;
    private static long flown;

    static void build(Script s, String only) {
        if (only.contains("recipes")) recipes(s);
        if (!only.equals("all") && !only.contains("survival")) return;
        s.run(Scenarios.cmd("gamerule show_advancement_messages false")).run(Scenarios.cmd("clear @p"))
            .run(Scenarios.cmd("advancement revoke @p everything")).run(Scenarios.cmd("recipe take @p *"))
            // gliders fold high up on purpose here; falling is what the mp case "rejoin" looks at
            .run(Scenarios.cmd("gamerule fall_damage false"))
            .server(server -> {
                player(server).removeAttached(GlideServer.HINTED);
                player(server).removeAttached(GlideServer.TRIP);
            })
            .run(Scenarios.cmd("tp @p -100.5 {g} 0.5 0 0")).waitTicks(100);
        hint(s);
        crafting(s);
        hands(s);
        hits(s);
        wear(s);
        leaving(s);
        longFlight(s);
        s.run(Scenarios.cmd("gamerule fall_damage true"));
    }

    // ------------------------------------------------------------------ the first glider

    private static void hint(Script s) {
        s.run(mc -> Hint.later = 20).run(mc -> count = Hint.received()).run(Scenarios.give()).waitTicks(40)
            .check("hint on the first glider", mc -> Hint.received() == count + 1 ? null : "shown " + (Hint.received() - count) + " times");
        Scenarios.still(s, "hint");
        s.run(Scenarios.cmd("clear @p")).waitTicks(25).run(Scenarios.give()).waitTicks(45)
            .check("hint only once", mc -> Hint.received() == count + 1 ? null : "shown " + (Hint.received() - count) + " times")
            .run(mc -> count = Hint.shown()).run(Scenarios.cmd("setblock -140 {g20} 0 glass")).run(Scenarios.cmd("tp @p -139.5 {g21} 0.5 0 0")).waitTicks(30)
            .check("the hint again at the first edge", mc -> Hint.shown() == count + 1 ? null : "shown " + (Hint.shown() - count) + " times")
            .waitTicks(30).check("and then no more", mc -> Hint.shown() == count + 1 ? null : "shown " + (Hint.shown() - count) + " times")
            .run(Scenarios.cmd("tp @p -100.5 {g} 0.5 0 0")).waitTicks(5);
    }

    // ------------------------------------------------------------------ the recipe, dyes, the anvil

    private static void crafting(Script s) {
        s.run(Scenarios.cmd("clear @p")).run(Scenarios.cmd("give @p white_wool 1")).waitTicks(10)
            .check("wool unlocks the recipe", mc -> player(mc).getRecipeBook().contains(ResourceKey.create(Registries.RECIPE, WingingIt.id("glider")))
                ? null : "not in the book")
            .server(server -> {
                ItemStack made = craft(server, 3, 3, List.of(of(Items.WOOL.white()), of(Items.WOOL.red()), of(Items.WOOL.blue()),
                    of(Items.STRING), of(Items.STICK), of(Items.STRING), ItemStack.EMPTY, of(Items.STICK), ItemStack.EMPTY));
                record("three wool, sticks and string make a glider", made.is(WingingIt.GLIDER), "made " + made);
                record("an undyed glider is cream", GliderItem.color(made) == GliderItem.CREAM, Integer.toHexString(GliderItem.color(made)));
                record("480 wear, one to a slot", made.getMaxDamage() == 480 && made.getMaxStackSize() == 1, made.getMaxDamage() + "");
                made.setDamageValue(100);
                ItemStack dyed = craft(server, 2, 1, List.of(made, of(Items.DYE.red())));
                record("a dye colours it and keeps its wear", dyed.is(WingingIt.GLIDER) && GliderItem.color(dyed) != GliderItem.CREAM
                    && dyed.getDamageValue() == 100, dyed + " " + Integer.toHexString(GliderItem.color(dyed)));
                ItemStack flag = craft(server, 2, 1, List.of(dyed, of(Items.BANNER.red())));
                record("a banner goes on the cloth and keeps its wear", flag.is(WingingIt.GLIDER) && !GliderItem.design(flag).isEmpty()
                    && flag.getDamageValue() == 100 && GliderItem.design(flag).size() == 1, flag + "");
                //? if >=1.21 {
                var enchantments = player(server).registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
                for (var key : List.of(Enchantments.UNBREAKING, Enchantments.MENDING))
                    record(key.identifier().getPath() + " applies", enchantments.getOrThrow(key).value().canEnchant(made), "refused");
                //?} else {
                /*for (var enchantment : List.of(Enchantments.UNBREAKING, Enchantments.MENDING))
                    record(enchantment.getDescriptionId() + " applies", enchantment.canEnchant(made), "refused");
                *///?}

                ItemStack mended = anvil(server, glider(479), of(Items.WOOL.green()));
                record("one wool mends a quarter", mended.getDamageValue() == 359 && !GliderItem.torn(mended), "damage " + mended.getDamageValue());
                ItemStack whole = anvil(server, glider(479), new ItemStack(Items.WOOL.white(), 4));
                record("four wool mend it all", whole.is(WingingIt.GLIDER) && whole.getDamageValue() == 0, "damage " + whole.getDamageValue());
                ItemStack both = anvil(server, glider(400), glider(400));
                record("two gliders combine", both.is(WingingIt.GLIDER) && both.getDamageValue() < 400, "damage " + both.getDamageValue());
            })
            .run(Scenarios.cmd("clear @p"))
            .run(Scenarios.cmd("setblock -101 {g} 2 water_cauldron[level=3]"))
            .run(Scenarios.cmd("item replace entity @p hotbar.0 with wingingit:glider[dyed_color=11546150]"))
            .run(mc -> mc.player.getInventory().setSelectedSlot(0))
            .run(Scenarios.cmd("tp @p -100.5 {g} 0.5 0 30")).waitTicks(20)
            .run(mc -> mc.options.keyUse.setDown(true)).waitTicks(3).run(mc -> mc.options.keyUse.setDown(false)).waitTicks(10)
            //? if >=1.20.5 {
            .check("a cauldron washes the dye out", mc -> held(mc).is(WingingIt.GLIDER) && !held(mc).has(DataComponents.DYED_COLOR)
                ? null : "holding " + held(mc) + " colour " + held(mc).get(DataComponents.DYED_COLOR))
            //?} else {
            /*// this version leaves an empty display tag behind
            .check("a cauldron washes the dye out", mc -> held(mc).is(WingingIt.GLIDER)
                && (held(mc).getTagElement("display") == null || !held(mc).getTagElement("display").contains("color"))
                ? null : "holding " + held(mc) + " " + held(mc).getTag())
            *///?}
            .run(Scenarios.cmd("setblock -101 {g} 2 water_cauldron[level=3]"))
            .run(Scenarios.cmd("item replace entity @p hotbar.0 with wingingit:glider")).waitTicks(20)
            .run(Scenarios.cmd("setblock -101 {g} 2 air"));
    }

    /** The crafting table with each recipe laid out: pictures for the page (1920x1080). */
    private static void recipes(Script s) {
        s.run(Scenarios.cmd("clear @p")).run(Scenarios.cmd("setblock 0 {g} 2 crafting_table")).run(Scenarios.cmd("tp @p 0.5 {g} 0.5 0 30"))
            .run(mc -> {
                mc.options.guiScale().set(3);
                mc.resizeGui();
            }).waitTicks(20);
        table(s, "recipe-glider", () -> List.of(of(Items.WOOL.white()), of(Items.WOOL.white()), of(Items.WOOL.white()),
            of(Items.STRING), of(Items.STICK), of(Items.STRING), ItemStack.EMPTY, of(Items.STICK), ItemStack.EMPTY));
        table(s, "recipe-dye", () -> List.of(ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, of(WingingIt.GLIDER), of(Items.DYE.red())));
        ItemStack[] banner = new ItemStack[1];
        s.run(Scenarios.cmd("item replace entity @p hotbar.0 with blue_banner[banner_patterns=[{pattern:\"minecraft:rhombus\",color:\"yellow\"},{pattern:\"minecraft:border\",color:\"yellow\"}]]"))
            .waitTicks(5).server(server -> banner[0] = player(server).getInventory().getItem(0).copy()).run(Scenarios.cmd("clear @p")).waitTicks(5);
        table(s, "recipe-banner", () -> List.of(ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, of(WingingIt.GLIDER), banner[0]));
    }

    private static void table(Script s, String name, java.util.function.Supplier<List<ItemStack>> grid) {
        s.run(mc -> {
                var at = new net.minecraft.core.BlockPos(0, Scenarios.ground, 2);
                mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(
                    net.minecraft.world.phys.Vec3.atCenterOf(at), net.minecraft.core.Direction.UP, at, false));
            })
            .until("the crafting table", 100, mc -> mc.player.containerMenu instanceof net.minecraft.world.inventory.CraftingMenu)
            .waitTicks(10)
            .server(server -> {
                List<ItemStack> items = grid.get();
                for (int i = 0; i < items.size(); i++) player(server).containerMenu.getSlot(i + 1).set(items.get(i));
            })
            .waitTicks(15)
            .check(name + " makes a glider", mc -> mc.player.containerMenu.getSlot(0).getItem().is(WingingIt.GLIDER) ? null
                : "result " + mc.player.containerMenu.getSlot(0).getItem());
        Scenarios.still(s, name);
        s.run(mc -> mc.player.closeContainer()).waitTicks(8).run(Scenarios.cmd("clear @p")).waitTicks(5);
    }

    // ------------------------------------------------------------------ both hands on the bar

    private static void hands(Script s) {
        s.run(Scenarios.cmd("clear @p")).run(Scenarios.give()).run(Scenarios.cmd("item replace entity @p weapon.offhand with snowball 16"))
            .run(Scenarios.heal());
        air(s, 80);
        s.check("opens", mc -> Scenarios.open(mc) ? null : "still folded").waitTicks(15)
            .run(click(mc -> mc.options.keyAttack)).waitTicks(3)
            .check("attack does not swing", mc -> mc.player.isSwinging() ? "swinging" : null)
            .run(mc -> mc.options.keyUse.setDown(true)).waitTicks(8).run(mc -> mc.options.keyUse.setDown(false))
            .check("use does nothing", mc -> mc.player.getOffhandItem().getCount() == 16 ? null : "snowballs " + mc.player.getOffhandItem().getCount())
            // a game that asks anyway is refused by the server
            .run(mc -> mc.getConnection().send(new ServerboundUseItemPacket(InteractionHand.OFF_HAND, 0, 0, 0))).waitTicks(5)
            .check("server refuses use", mc -> player(mc).getOffhandItem().getCount() == 16 ? null : "snowballs " + player(mc).getOffhandItem().getCount())
            .check("still flying", mc -> Scenarios.open(mc) && Scenarios.server(mc) ? null : "folded")
            .run(click(mc -> mc.options.keySwapOffhand)).waitTicks(5)
            .check("swapping hands folds", mc -> !Scenarios.open(mc) && !Scenarios.server(mc) ? null : "still open")
            .waitTicks(8).run(Scenarios.tap(true)).waitTicks(2).run(Scenarios.tap(false)).waitTicks(5)
            .check("flies from the offhand", mc -> Scenarios.open(mc) && Scenarios.server(mc) && mc.player.getOffhandItem().is(WingingIt.GLIDER)
                ? null : "folded, offhand " + mc.player.getOffhandItem())
            .run(mc -> mc.player.getInventory().setSelectedSlot(3)).waitTicks(5)
            .check("the slot change folds an offhand glider", mc -> !Scenarios.open(mc) && !Scenarios.server(mc) ? null : "still open")
            .run(mc -> mc.player.getInventory().setSelectedSlot(0))
            .run(Scenarios.cmd("clear @p")).run(Scenarios.give()).waitTicks(8);
        air(s, 80);
        s.check("opens again", mc -> Scenarios.open(mc) ? null : "still folded").waitTicks(5)
            .run(click(mc -> mc.options.keyDrop)).waitTicks(5)
            .check("the drop key holds on", mc -> Scenarios.open(mc) && Scenarios.server(mc) ? null : "folded")
            .run(Scenarios.cmd("item replace entity @p hotbar.0 with air")).waitTicks(5)
            .check("losing it folds", mc -> !Scenarios.open(mc) && !Scenarios.server(mc) ? null : "still open")
            .run(Scenarios.cmd("kill @e[type=item]")).run(Scenarios.cmd("clear @p"))
            .run(Scenarios.cmd("item replace entity @p weapon.offhand with snowball 16"))
            .run(Scenarios.cmd("tp @p -100.5 {g} 0.5 0 0")).run(Scenarios.heal()).waitTicks(20)
            // the same clicks with folded wings do work
            .run(click(mc -> mc.options.keyAttack)).waitTicks(3).run(mc -> swung = mc.player.isSwinging() ? 1 : 0)
            .check("attack swings on the ground", mc -> swung == 1 ? null : "no swing")
            .run(mc -> mc.options.keyUse.setDown(true)).waitTicks(3).run(mc -> mc.options.keyUse.setDown(false)).waitTicks(5)
            .check("use works on the ground", mc -> player(mc).getOffhandItem().getCount() < 16 ? null : "nothing thrown");
    }

    // ------------------------------------------------------------------ being hit

    private static void hits(Script s) {
        s.run(Scenarios.cmd("clear @p")).run(Scenarios.give()).run(Scenarios.heal()).waitTicks(20);
        air(s, 90);
        s.waitTicks(15).run(Scenarios.cmd("damage @p 7 minecraft:generic")).waitTicks(15)
            .check("a lighter hit keeps it open", mc -> Scenarios.open(mc) && Scenarios.server(mc) ? null : "folded")
            .run(Scenarios.cmd("damage @p 8 minecraft:generic")).waitTicks(4)
            .check("4 hearts fold it", mc -> !Scenarios.open(mc) && !Scenarios.server(mc) ? null : "still open")
            .run(Scenarios.tap(true)).waitTicks(2).run(Scenarios.tap(false)).waitTicks(3)
            .check("shut for a second", mc -> Scenarios.open(mc) ? "opened at once" : null)
            .waitTicks(24).run(Scenarios.tap(true)).waitTicks(2).run(Scenarios.tap(false)).waitTicks(5)
            .check("opens after a second", mc -> Scenarios.open(mc) && Scenarios.server(mc) ? null : "still folded")
            .run(Scenarios.cmd("tp @p -100.5 {g} 0.5 0 0")).run(Scenarios.heal()).waitTicks(20);
    }

    // ------------------------------------------------------------------ wear

    private static void wear(Script s) {
        s.run(Scenarios.cmd("clear @p")).run(Scenarios.give()).waitTicks(5);
        air(s, 90);
        s.waitTicks(101)
            .check("a point every 2 seconds", mc -> {
                int d = player(mc).getMainHandItem().getDamageValue();
                return d >= 2 && d <= 3 ? null : "damage " + d + " after 5 s";
            })
            .server(server -> Config.get().rules.wear = false).run(mc -> wearAt = player(mc).getMainHandItem().getDamageValue())
            .waitTicks(100)
            .check("no wear when the server says so", mc -> player(mc).getMainHandItem().getDamageValue() == wearAt
                ? null : "went from " + wearAt + " to " + player(mc).getMainHandItem().getDamageValue())
            .server(server -> Config.get().rules.wear = true)
            .run(Scenarios.cmd("tp @p -100.5 {g} 0.5 0 0")).waitTicks(20)
            .run(Scenarios.cmd("item replace entity @p hotbar.0 with wingingit:glider[damage=478]")).waitTicks(5);
        air(s, 90);
        s.waitTicks(101)
            .check("worn out in the air, still flying", mc -> Scenarios.open(mc) && Scenarios.server(mc) && GliderItem.torn(held(mc))
                ? null : "open " + Scenarios.open(mc) + " damage " + held(mc).getDamageValue())
            .server(server -> {
                ServerPlayer p = player(server);
                //? if >=26.1 {
                p.getMainHandItem().hurtAndBreak(50, p.level(), p, item -> {});
                //?} else if >=1.21 {
                /*p.getMainHandItem().hurtAndBreak(50, p.serverLevel(), p, item -> {});
                *///?} else {
                /*p.getMainHandItem().hurtAndBreak(50, p, item -> {});
                *///?}
                record("nothing breaks it", p.getMainHandItem().is(WingingIt.GLIDER) && p.getMainHandItem().getDamageValue() == 479,
                    "holding " + p.getMainHandItem() + " damage " + p.getMainHandItem().getDamageValue());
            })
            .run(Scenarios.cmd("item replace entity @p hotbar.0 with wingingit:glider[damage=200,enchantments={mending:1}]")).waitTicks(5)
            .server(server -> {
                ServerPlayer p = player(server);
                p.takeXpDelay = 0;
                ExperienceOrb orb = new ExperienceOrb(p.level(), p.getX(), p.getY(), p.getZ(), 20);
                p.level().addFreshEntity(orb);
                orb.playerTouch(p);
                record("mending works in flight", p.getMainHandItem().getDamageValue() < 200 && Glide.of(p).open(),
                    "damage " + p.getMainHandItem().getDamageValue() + " open " + Glide.of(p).open());
            })
            .run(Scenarios.cmd("item replace entity @p hotbar.0 with wingingit:glider[damage=479]")).waitTicks(3)
            .run(mc -> mc.options.keyShift.setDown(true)).waitTicks(8).run(mc -> mc.options.keyShift.setDown(false)).waitTicks(10)
            .run(Scenarios.tap(true)).waitTicks(2).run(Scenarios.tap(false)).waitTicks(5)
            .check("a torn one stays shut", mc -> !Scenarios.open(mc) && !Scenarios.server(mc) ? null : "opened")
            .check("the tooltip says why", mc -> {
                //? if >=1.21 {
                String lines = String.join(" | ", held(mc).getTooltipLines(Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL)
                    .stream().map(Component::getString).toList());
                //?} else {
                /*String lines = String.join(" | ", held(mc).getTooltipLines(mc.player, TooltipFlag.NORMAL).stream().map(Component::getString).toList());
                *///?}
                return lines.contains("Torn. Mend it with wool") ? null : lines;
            })
            .run(Scenarios.cmd("tp @p -100.5 {g} 0.5 0 0")).run(Scenarios.heal()).waitTicks(30)
            .run(mc -> mc.gui.setScreen(new Tooltip(held(mc)))).waitTicks(5);
        Scenarios.still(s, "tooltip_torn");
        s.run(mc -> mc.gui.setScreen(null)).waitTicks(5);
    }

    /** The game's own tooltip of one item, on an otherwise empty screen. */
    private static final class Tooltip extends Screen {
        private final ItemStack stack;

        Tooltip(ItemStack stack) {
            super(Component.empty());
            this.stack = stack.copy();
        }

        //? if >=26.1 {
        @Override
//? if >=26.4 {
        /*public void extractRenderState(GuiGraphicsExtractor graphics) {
        *///?} else {
        public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        //?}
            graphics.item(stack, width / 2 - 40, height / 2);
            graphics.itemDecorations(font, stack, width / 2 - 40, height / 2);
            graphics.setTooltipForNextFrame(font, stack, width / 2 - 20, height / 2);
        }
        //?} else {
        /*@Override
        public void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
            super.render(graphics, mouseX, mouseY, a);
            graphics.renderItem(stack, width / 2 - 40, height / 2);
            graphics.renderItemDecorations(font, stack, width / 2 - 40, height / 2);
            graphics.renderTooltip(font, stack, width / 2 - 20, height / 2);
        }
        *///?}
    }

    // ------------------------------------------------------------------ mounting and dying

    private static void leaving(Script s) {
        s.run(Scenarios.cmd("clear @p")).run(Scenarios.give()).waitTicks(5);
        air(s, 60);
        s.run(Scenarios.cmd("execute at @p run summon oak_boat ~ ~ ~")).run(Scenarios.cmd("ride @p mount @e[type=oak_boat,limit=1,sort=nearest]"))
            .waitTicks(20)
            .check("mounting folds", mc -> !Scenarios.open(mc) && !Scenarios.server(mc) ? null : "still open")
            .check("mounting ends the flight", mc -> player(mc).getAttached(GlideServer.TRIP) == null ? null : "trip left behind")
            .run(Scenarios.cmd("ride @p dismount")).run(Scenarios.cmd("kill @e[type=oak_boat]")).run(Scenarios.cmd("kill @e[type=item]")).waitTicks(20);
        air(s, 60);
        s.run(Scenarios.cmd("kill @p")).waitTicks(30).run(mc -> mc.player.respawn()).waitTicks(60)
            .check("death leaves nothing behind", mc -> mc.player.isAlive() && !Scenarios.open(mc) && !Scenarios.server(mc)
                && player(mc).getAttached(GlideServer.TRIP) == null ? null : "alive " + mc.player.isAlive() + " open " + Scenarios.open(mc))
            .run(mc -> mc.gui.setScreen(null)).run(Scenarios.cmd("kill @e[type=item]")).run(Scenarios.cmd("tp @p -100.5 {g} 0.5 0 0")).waitTicks(20);
    }

    // ------------------------------------------------------------------ a long flight: card, statistic, advancements

    private static void longFlight(Script s) {
        s.run(Scenarios.cmd("clear @p")).run(Scenarios.cmd("advancement revoke @p everything")).run(Scenarios.give()).run(Scenarios.heal())
            .run(mc -> flown = stat(mc)).waitTicks(10);
        air(s, 90);
        s.waitTicks(20)
            .check("Winging It granted", mc -> done(mc, "winging_it") ? null : "not granted")
            .check("Free Lift not yet", mc -> done(mc, "free_lift") ? "granted on a glide" : null)
            .check("No Rockets not yet", mc -> done(mc, "no_rockets_needed") ? "granted early" : null)
            .run(Scenarios.cmd("tick rate 60"))
            .until("low", 4800, mc -> mc.player.getY() < Scenarios.ground + 8)
            .run(Scenarios.cmd("tick rate 20")).until("landing", 600, mc -> !Scenarios.open(mc))
            .until("the card", 100, mc -> LandingCard.showing() > 0).waitTicks(15)
            .check("the card says how far", mc -> LandingCard.text().contains("blocks") ? null : "card " + LandingCard.text())
            .run(mc -> WingingItClient.LOG.info("[selftest] card: {}", LandingCard.text()));
        Scenarios.still(s, "landing_card");
        s.check("statistic counted", mc -> stat(mc) - flown > 40_000 ? null : "counted " + (stat(mc) - flown) + " cm")
            .waitTicks(70)
            .check("the card goes away", mc -> LandingCard.showing() == 0 ? null : "still there");
        s.run(Scenarios.cmd("tp @p -100.5 {g} 0.5 0 0")).waitTicks(20);
        air(s, 90);
        // the thresholds, without flying a kilometre or finding a cliff
        s.waitTicks(15).server(server -> {
                Trip trip = player(server).getAttached(GlideServer.TRIP);
                trip.distance = 995;
                trip.from -= 55;
            }).waitTicks(30)
            .check("Free Lift granted", mc -> done(mc, "free_lift") ? null : "not granted")
            .check("No Rockets Needed granted", mc -> done(mc, "no_rockets_needed") ? null : "not granted")
            .run(Scenarios.cmd("tp @p -100.5 {g} 0.5 0 0")).run(Scenarios.cmd("gamerule show_advancement_messages true")).waitTicks(10);
    }

    // ------------------------------------------------------------------ a server left mid-flight

    /** Two visits of one player: the first quits high over the campfire, the second finds them still up there. */
    static Script rejoin(String mode) {
        Script s = new Script();
        if (mode.equals("mp-leaver")) {
            s.until("wind", 200, mc -> ClientSky.known())
                .until("glider in hand", 1200, mc -> Glide.held(mc.player) && mc.player.onGround() && mc.player.getX() > 8)
                .waitTicks(60)
                .run(Scenarios.look(0, 0)).run(Scenarios.tap(true)).waitTicks(2).run(Scenarios.tap(false)).waitTicks(4)
                .run(Scenarios.tap(true)).waitTicks(2).run(Scenarios.tap(false))
                .check("opens over the fire", mc -> Scenarios.open(mc) ? null : "still folded")
                .run(mc -> Scenarios.ground = (int) mc.player.getY())
                .until("height", 2400, mc -> {
                    Scenarios.circle(mc, 8.5, 8.5, 3.6);
                    return mc.player.getY() - Scenarios.ground > 30;
                })
                .check("leaves while flying", mc -> Scenarios.open(mc) ? null : "folded");
        } else {
            s.until("the world", 1200, mc -> mc.player != null && mc.gui.screen() == null).waitTicks(5)
                .check("comes back in mid-air", mc -> !mc.player.onGround() && mc.player.getY() > -45 ? null
                    : "at " + mc.player.getY() + " on ground " + mc.player.onGround())
                .until("the ground", 200, mc -> mc.player.onGround()).waitTicks(20)
                .check("the fall doesn't hurt", Scenarios.unhurt());
        }
        return s;
    }

    // ------------------------------------------------------------------ helpers

    /** Up in the air well away from the other scenes' blocks, then opens. */
    private static void air(Script s, int up) {
        s.run(Scenarios.cmd("tp @p -100.5 {g" + up + "} 0.5 0 0")).waitTicks(12)
            .run(Scenarios.tap(true)).waitTicks(2).run(Scenarios.tap(false)).waitTicks(2);
    }

    private static Consumer<Minecraft> click(java.util.function.Function<Minecraft, KeyMapping> key) {
        return mc -> KeyMapping.click(InputConstants.getKey(key.apply(mc).saveString()));
    }

    private static ItemStack held(Minecraft mc) {
        return mc.player.getMainHandItem();
    }

    private static ServerPlayer player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }

    private static ServerPlayer player(Minecraft mc) {
        return player(mc.getSingleplayerServer());
    }

    private static ItemStack of(Item item) {
        return new ItemStack(item);
    }

    private static ItemStack glider(int damage) {
        ItemStack stack = of(WingingIt.GLIDER);
        stack.setDamageValue(damage);
        return stack;
    }

    private static ItemStack craft(MinecraftServer server, int width, int height, List<ItemStack> items) {
        //? if >=26.1 {
        CraftingInput input = CraftingInput.of(width, height, items);
        return server.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, server.overworld())
            .map(r -> r.value().assemble(input)).orElse(ItemStack.EMPTY);
        //?} else if >=1.21 {
        /*CraftingInput input = CraftingInput.of(width, height, items);
        return server.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, server.overworld())
            .map(r -> r.value().assemble(input, server.registryAccess())).orElse(ItemStack.EMPTY);
        *///?} else {
        /*var table = new net.minecraft.world.inventory.TransientCraftingContainer(
            new net.minecraft.world.inventory.CraftingMenu(99, player(server).getInventory()), width, height);
        for (int i = 0; i < items.size(); i++) table.setItem(i, items.get(i));
        return server.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, table, server.overworld())
            .map(r -> r.assemble(table, server.registryAccess())).orElse(ItemStack.EMPTY);
        *///?}
    }

    private static ItemStack anvil(MinecraftServer server, ItemStack first, ItemStack second) {
        AnvilMenu menu = new AnvilMenu(99, player(server).getInventory());
        menu.getSlot(0).set(first);
        menu.getSlot(1).set(second);
        menu.createResult();
        ItemStack result = menu.getSlot(2).getItem().copy();
        menu.getSlot(0).set(ItemStack.EMPTY);
        menu.getSlot(1).set(ItemStack.EMPTY);
        return result;
    }

    private static boolean done(Minecraft mc, String name) {
        var advancement = mc.getSingleplayerServer().getAdvancements().get(WingingIt.id(name));
        return advancement != null && player(mc).getAdvancements().getOrStartProgress(advancement).isDone();
    }

    private static long stat(Minecraft mc) {
        return player(mc).getStats().getValue(Stats.CUSTOM.get(GlideServer.GLIDE_ONE_CM));
    }

    private static void record(String name, boolean pass, String detail) {
        SelfTest.record(name, pass, pass ? "ok" : detail);
    }
}
