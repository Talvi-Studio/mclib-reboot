package mchorse.mclib.commands.model;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.LiteralMessage;
import net.minecraft.command.CommandSource;
import net.minecraft.command.arguments.ArgumentTypes;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicBoolean;

public final class CommandRegression {
    interface Check { void run() throws Exception; }
    static int passed, failed;
    static void test(String name, Check c) {
        try { c.run(); passed++; System.out.println("PASS " + name); }
        catch (Throwable e) { failed++; System.err.println("FAIL " + name); e.printStackTrace(); }
    }
    static void check(boolean value) { if (!value) throw new AssertionError(); }
    static void rejects(Class<? extends Throwable> type, Check c) throws Exception {
        try { c.run(); } catch (Throwable e) { if (type.isInstance(e)) return; throw new AssertionError("Wrong exception", e); }
        throw new AssertionError("Expected " + type.getName());
    }
    static CommandSpec leaf(String name) { return CommandSpec.named(name).executes(c -> 1).build(); }
    static CommandDispatcher<CommandSource> register(CommandSpec s) {
        CommandDispatcher<CommandSource> d = new CommandDispatcher<>(); BrigadierBridge.register(d,s); return d;
    }
    public static void main(String[] args) throws Exception {
        // No live world: use Minecraft's inert source, not a fabricated server/player.
        ArgumentTypes.bootStrap();
        CommandSource source = new CommandSource(
            net.minecraft.command.ICommandSource.NULL,
            new net.minecraft.util.math.vector.Vector3d(0, 0, 0),
            new net.minecraft.util.math.vector.Vector2f(0, 0),
            null,
            4,
            "Regression",
            new net.minecraft.util.text.StringTextComponent("Regression"),
            null,
            null
        );
        test("empty declaration", () -> rejects(IllegalStateException.class, () -> CommandSpec.named("empty").build()));
        test("duplicate child", () -> rejects(IllegalArgumentException.class, () -> CommandSpec.named("root").add(leaf("a")).add(leaf("a"))));
        test("duplicate argument", () -> rejects(IllegalArgumentException.class, () -> CommandSpec.named("root").argument(Arguments.word("a")).argument(Arguments.word("a"))));
        test("optional before required", () -> rejects(IllegalArgumentException.class, () -> CommandSpec.named("root").argument(Arguments.word("a").optional("x")).argument(Arguments.word("b"))));
        test("raw greedy terminal", () -> rejects(IllegalArgumentException.class, () -> CommandSpec.named("root").argument(ArgumentSpec.of("a",StringArgumentType.greedyString(),String.class)).argument(Arguments.word("b"))));
        test("invalid defaults", () -> { rejects(IllegalArgumentException.class, () -> Arguments.integer("a",1,5).optional(6)); rejects(IllegalArgumentException.class, () -> Arguments.decimal("a",0,5).optional(Double.NaN)); rejects(IllegalArgumentException.class, () -> Arguments.word("a").optional("two words")); });
        test("validator default", () -> rejects(IllegalArgumentException.class, () -> Arguments.word("a").optional("x").validate(v -> v.length()>1)));
        test("depth limit", () -> { CommandSpec s=leaf("x"); for(int i=1;i<32;i++) s=CommandSpec.named("x").add(s).build(); final CommandSpec deep=s; rejects(IllegalStateException.class, () -> CommandSpec.named("x").add(deep).build()); });
        test("optional execution and native context", () -> { CommandDispatcher<CommandSource> d=register(CommandSpec.named("count").argument(Arguments.integer("n",1,9).optional(3)).executes(c -> { check(c.getNativeContext()!=null); return c.getInt("n"); }).build()); check(d.execute("count",source)==3); check(d.execute("count 7",source)==7); rejects(CommandSyntaxException.class, () -> d.execute("count 10",source)); });
        test("semantic validation before executor", () -> { AtomicInteger calls=new AtomicInteger(); CommandDispatcher<CommandSource> d=register(CommandSpec.named("name").argument(Arguments.word("n").validate(v->v.length()>2)).executes(c->calls.incrementAndGet()).build()); rejects(CommandSyntaxException.class, () -> d.execute("name x",source)); check(calls.get()==0); check(d.execute("name abc",source)==1); });
        test("help positional collision", () -> { CommandDispatcher<CommandSource> d=register(CommandSpec.named("spawn").argument(Arguments.word("name")).executes(c->c.getString("name").equals("help")?7:1).build()); check(d.execute("spawn help",source)==7); check(d.getRoot().getChild("spawn:help")!=null); });
        test("explicit help conflict atomic", () -> { CommandDispatcher<CommandSource> d=new CommandDispatcher<>(); rejects(IllegalArgumentException.class, () -> BrigadierBridge.register(d,CommandSpec.named("spawn").help(HelpMode.BOTH).argument(Arguments.word("name")).executes(c->1).build())); check(d.getRoot().getChildren().isEmpty()); });
        test("aliases and inherited requirements", () -> { AtomicBoolean allowed=new AtomicBoolean(true); CommandSpec s=CommandSpec.named("root").alias("r").requires(c->allowed.get()).add(CommandSpec.named("child").alias("c").executes(c->9).build()).build(); CommandDispatcher<CommandSource> d=register(s); check(d.execute("r c",source)==9); allowed.set(false); rejects(CommandSyntaxException.class, () -> d.execute("r c",source)); rejects(CommandSyntaxException.class, () -> d.execute("root:help child",source)); });
        test("alias conflict atomic", () -> { CommandDispatcher<CommandSource> d=new CommandDispatcher<>(); CommandSpec s=CommandSpec.named("root").add(leaf("a")).add(CommandSpec.named("b").alias("a").executes(c->1).build()).build(); rejects(IllegalArgumentException.class, () -> BrigadierBridge.register(d,s)); check(d.getRoot().getChildren().isEmpty()); });
        test("native exception preserved", () -> { CommandSyntaxException expected=new SimpleCommandExceptionType(new LiteralMessage("expected")).create(); CommandDispatcher<CommandSource> d=register(CommandSpec.named("fail").executes(c->{throw expected;}).build()); try { d.execute("fail",source); throw new AssertionError(); } catch(CommandSyntaxException e) { check(e==expected); } });
        test("unexpected exception sanitized", () -> { CommandDispatcher<CommandSource> d=register(CommandSpec.named("fail").executes(c->{throw new IllegalStateException("secret-marker");}).build()); try { d.execute("fail",source); throw new AssertionError(); } catch(CommandSyntaxException e) { check(!e.getMessage().contains("secret-marker")); } });
        test("help page range", () -> { CommandDispatcher<CommandSource> d=register(leaf("root")); rejects(CommandSyntaxException.class, () -> d.execute("root:help page 2",source)); });

        test("registration budget exact boundary", () -> {
            CommandSpec.Builder b = CommandSpec.named("budget")
                .help(HelpMode.DISABLED);
            for (int i = 0; i < 1023; i++)
                b.add(CommandSpec.named("n" + i)
                    .help(HelpMode.DISABLED)
                    .executes(c -> 1).build());
            CommandDispatcher<CommandSource> d = register(b.build());
            check(d.getRoot().getChild("budget") != null);
            check(d.execute("budget n1022", source) == 1);
        });

        test("registration budget overflow", () -> {
            CommandSpec.Builder b = CommandSpec.named("budget")
                .help(HelpMode.DISABLED);
            for (int i = 0; i < 1024; i++)
                b.add(CommandSpec.named("n" + i)
                    .help(HelpMode.DISABLED)
                    .executes(c -> 1).build());
            rejects(IllegalArgumentException.class,
                () -> register(b.build()));
        });

        test("registration budget includes local help", () -> {
            CommandSpec.Builder b = CommandSpec.named("budget");
            for (int i = 0; i < 409; i++)
                b.add(leaf("n" + i));
            rejects(IllegalArgumentException.class,
                () -> register(b.build()));
        });

        test("registration budget includes aliases", () -> {
            CommandSpec.Builder b = CommandSpec.named("budget")
                .alias("b")
                .help(HelpMode.DISABLED);
            for (int i = 0; i < 819; i++)
                b.add(CommandSpec.named("n" + i)
                    .help(HelpMode.DISABLED)
                    .executes(c -> 1).build());
            rejects(IllegalArgumentException.class,
                () -> register(b.build()));
        });

        test("registration budget failure atomic", () -> {
            CommandDispatcher<CommandSource> d =
                register(leaf("existing"));
            int before = d.getRoot().getChildren().size();
            CommandSpec.Builder b = CommandSpec.named("budget")
                .help(HelpMode.DISABLED);
            for (int i = 0; i < 1024; i++)
                b.add(CommandSpec.named("n" + i)
                    .help(HelpMode.DISABLED)
                    .executes(c -> 1).build());
            rejects(IllegalArgumentException.class,
                () -> BrigadierBridge.register(d, b.build()));
            check(d.getRoot().getChildren().size() == before);
            check(d.getRoot().getChild("budget") == null);
            check(d.getRoot().getChild("budget:help") == null);
            check(d.execute("existing", source) == 1);
        });

        System.out.println("COMMAND REGRESSION: passed="+passed+" failed="+failed);
        if(failed!=0) throw new AssertionError("Regression failures: "+failed);
    }
}
