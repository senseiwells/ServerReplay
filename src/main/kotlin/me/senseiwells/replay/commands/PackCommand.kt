package me.senseiwells.replay.commands

import com.mojang.brigadier.Command
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import com.mojang.brigadier.suggestion.Suggestions
import com.mojang.brigadier.suggestion.SuggestionsBuilder
import net.casual.arcade.commands.CommandTree
import net.casual.arcade.commands.utils.argument
import net.casual.arcade.commands.utils.literal
import net.casual.arcade.commands.utils.player
import net.casual.arcade.pack.utils.ResourcePackUtils.getAllPackStates
import net.minecraft.commands.CommandBuildContext
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.ServerPlayerSuggestionContext
import net.minecraft.commands.arguments.StringArgument
import net.minecraft.commands.arguments.UuidArgument
import net.minecraft.commands.suggestions.SuggestionContext
import net.minecraft.commands.suggestions.SuggestionProviders
import net.minecraft.network.protocol.common.ClientboundResourcePackPopPacket
import net.minecraft.network.protocol.common.ClientboundResourcePackPushPacket
import net.minecraft.server.MinecraftServer
import java.util.*
import java.util.concurrent.CompletableFuture

object PackCommand: CommandTree<CommandSourceStack> {
    override fun create(buildContext: CommandBuildContext): LiteralArgumentBuilder<CommandSourceStack> {
        return CommandTree.buildLiteral("resource-pack") {
            literal("push") {
                argument("url", StringArgument.string()) {
                    executes(::pushPackSimple)
                    argument("uuid", UuidArgument.uuid()) {
                        executes(::pushPack)
                    }
                }
            }
            literal("pop") {
                argument("uuid", UuidArgument.uuid()) {
                    suggests(SuggestionProviders.serverOnly(::suggestPacks))
                    executes(::popPack)
                }
            }
        }
    }

    private fun pushPackSimple(context: CommandContext<CommandSourceStack>): Int {
        val url = StringArgument.getString(context, "url")
        val uuid = UUID.nameUUIDFromBytes(url.encodeToByteArray())
        return this.pushPack(context, uuid)
    }

    private fun pushPack(
        context: CommandContext<CommandSourceStack>,
        uuid: UUID = UuidArgument.getUuid(context, "uuid")
    ): Int {
        val url = StringArgument.getString(context, "url")
        val packet = ClientboundResourcePackPushPacket(uuid, url, "", false, Optional.empty())
        for (player in context.source.server.playerList.players) {
            player.connection.send(packet)
        }
        return Command.SINGLE_SUCCESS
    }

    private fun popPack(context: CommandContext<CommandSourceStack>): Int {
        val uuid = UuidArgument.getUuid(context, "uuid")
        val packet = ClientboundResourcePackPopPacket(Optional.of(uuid))
        for (player in context.source.server.playerList.players) {
            player.connection.send(packet)
        }
        return Command.SINGLE_SUCCESS
    }

    private fun suggestPacks(
        @Suppress("UNUSED_PARAMETER")
        server: MinecraftServer,
        context: CommandContext<out SuggestionContext>,
        builder: SuggestionsBuilder
    ): CompletableFuture<Suggestions> {
        val source = context.source as? ServerPlayerSuggestionContext ?: return Suggestions.empty()
        val packs = source.player.getAllPackStates().map { state -> state.info.uuid.toString() }
        return SuggestionContext.suggest(packs, builder)
    }
}