/*
 * DeluxeCoinflip Plugin
 * Copyright (c) 2021 - 2025 Zithium Studios. All rights reserved.
 */

package net.zithium.deluxecoinflip.command;

import net.zithium.deluxecoinflip.DeluxeCoinflipPlugin;
import net.zithium.deluxecoinflip.api.events.CoinflipCreatedEvent;
import net.zithium.deluxecoinflip.cache.ActiveGamesCache;
import net.zithium.deluxecoinflip.config.ConfigType;
import net.zithium.deluxecoinflip.config.Messages;
import net.zithium.deluxecoinflip.economy.EconomyManager;
import net.zithium.deluxecoinflip.economy.provider.EconomyProvider;
import net.zithium.deluxecoinflip.game.CoinflipGame;
import net.zithium.deluxecoinflip.game.GameManager;
import net.zithium.deluxecoinflip.storage.PlayerData;
import net.zithium.deluxecoinflip.utility.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.incendo.cloud.annotation.specifier.Greedy;
import org.incendo.cloud.annotations.Argument;
import org.incendo.cloud.annotations.Command;
import org.incendo.cloud.annotations.CommandDescription;
import org.incendo.cloud.annotations.Permission;
import org.incendo.cloud.annotations.suggestion.Suggestions;
import org.incendo.cloud.context.CommandContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@CommandDescription("Main command for using DeluxeCoinflip")
public class CoinflipCommand {

    private final DeluxeCoinflipPlugin plugin;
    private final EconomyManager economyManager;
    private final GameManager gameManager;
    private final ActiveGamesCache activeGamesCache;

    public CoinflipCommand(final DeluxeCoinflipPlugin plugin) {
        this.plugin = plugin;
        this.economyManager = plugin.getEconomyManager();
        this.gameManager = plugin.getGameManager();
        this.activeGamesCache = plugin.getActiveGamesCache();
    }

    @Command("coinflip|cf")
    public void defaultCommand(final CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Console cannot open the coinflip GUI, use /coinflip help");
            return;
        }

        plugin.getInventoryManager().getGamesGUI().openInventory(player);
    }

    @Command("coinflip|cf reload")
    @Permission("coinflip.reload")
    public void reloadSubCommand(final CommandSender sender) {
        plugin.reload();
        Messages.RELOAD.send(sender);
    }

    @Command("coinflip|cf help")
    public void helpSubCommand(final CommandSender sender) {
        Messages.HELP_DEFAULT.send(sender, "{PROVIDERS}",
            economyManager.getEconomyProviders().values().stream()
                .map(p -> p.getDisplayName().toLowerCase())
                .collect(Collectors.joining(", ")));

        if (sender.hasPermission("coinflip.admin")) {
            Messages.HELP_ADMIN.send(sender);
        }
    }

//    @Subcommand("about")
//    public void aboutSubCommand(final CommandSender sender) {
//        // We are fully aware of this deprecation.
//        @SuppressWarnings("deprecation")
//        final String pluginVersion = plugin.getDescription().getVersion();
//
//        sender.sendMessage("");
//        sender.sendMessage(TextUtil.color("&e&lDeluxeCoinflip"));
//        sender.sendMessage(TextUtil.color("&eVersion: &fv" + pluginVersion));
//        sender.sendMessage(TextUtil.color("&eAuthor: &fItzSave"));
//
//        if (!TextUtil.isValidDownload()) {
//            sender.sendMessage(TextUtil.color("&4Registered to: &cFailed to find licensed owner to this plugin. Contact developer to report possible leak (itzsave)."));
//        } else if (TextUtil.isBuiltByBit()) {
//            sender.sendMessage(TextUtil.color("&4Registered to: &chttps://builtbybit.com/members/%%__USER__%%/"));
//        } else {
//            sender.sendMessage(TextUtil.color("&4Registered to: &chttps://www.spigotmc.org/members/%%__USER__%%/"));
//        }
//
//        sender.sendMessage("");
//    }

    @Command("coinflip|cf toggle")
    public void toggleSubCommand(final CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can toggle broadcast messages.");
            return;
        }

        Optional<PlayerData> playerDataOptional = plugin.getStorageManager().getPlayer(player.getUniqueId());

        if (playerDataOptional.isEmpty()) {
            sender.sendMessage(TextUtil.color("&cYour player data has not loaded yet, please wait a few moments or relog."));
            return;
        }

        PlayerData playerData = playerDataOptional.get();
        if (playerData.isDisplayBroadcastMessages()) {
            Messages.BROADCASTS_TOGGLED_OFF.send(player);
            playerData.setDisplayBroadcastMessages(false);
        } else {
            Messages.BROADCASTS_TOGGLED_ON.send(player);
            playerData.setDisplayBroadcastMessages(true);
        }
    }

    @Command("coinflip|cf delete|remove")
    public void deleteSubCommand(final CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can remove a coinflip game.");
            return;
        }

        UUID uuid = player.getUniqueId();
        if (gameManager.getCoinflipGames().containsKey(uuid)) {
            final CoinflipGame game = gameManager.getCoinflipGames().get(uuid);

            economyManager.getEconomyProvider(game.getProvider()).deposit(player, game.getAmount(),
                    "Coinflip bet refunded (" + TextUtil.numberFormat(game.getAmount()) + " - game deleted by " + player.getName() + ")");
            gameManager.removeCoinflipGame(uuid);
            Messages.DELETED_GAME.sendCurrency(player, game.getProvider());
        } else {
            Messages.GAME_NOT_FOUND.send(player);
        }
    }

    @Suggestions("coinflip-providers")
    public List<String> suggestProviders(final CommandContext<CommandSender> context, final String input) {
        return economyManager.getEconomyProviders().values().stream()
            .map(EconomyProvider::getDisplayName)
            .toList();
    }

    // The currency is greedy as display names can contain spaces, e.g. "Quest Points".
    @Command("coinflip|cf create|new <amount> [currency]")
    public void createSubCommand(final Player player,
                                 @Argument("amount") final String amountInput,
                                 @Argument(value = "currency", suggestions = "coinflip-providers") @Greedy final String currencyProvider) {
        final Long parsed = TextUtil.parseAmountToLong(amountInput);
        if (parsed == null) {
            Messages.INVALID_AMOUNT.send(player, "{INPUT}", amountInput);
            return;
        }

        final long amount = parsed;

        if (gameManager.getCoinflipGames().containsKey(player.getUniqueId()) || activeGamesCache.isInGame(player.getUniqueId())) {
            Messages.GAME_ACTIVE.send(player);
            return;
        }

        final FileConfiguration config = plugin.getConfigHandler(ConfigType.CONFIG).getConfig();

        if (amount > config.getLong("settings.maximum-bet")) {
            long maxBet = config.getLong("settings.maximum-bet");
            Messages.CREATE_MAXIMUM_AMOUNT.send(player,
                "{MAX_BET}", TextUtil.numberFormat(maxBet),
                "{MAX_BET_SHORT}", TextUtil.format(maxBet));
            return;
        }

        if (amount < config.getLong("settings.minimum-bet")) {
            long minBet = config.getLong("settings.minimum-bet");
            Messages.CREATE_MINIMUM_AMOUNT.send(player,
                "{MIN_BET}", TextUtil.numberFormat(minBet),
                "{MIN_BET_SHORT}", TextUtil.format(minBet));
            return;
        }

        final List<EconomyProvider> providers = new ArrayList<>(economyManager.getEconomyProviders().values());
        if (providers.isEmpty()) {
            player.sendMessage(TextUtil.color("&cThere are no economy providers found or not enabled in the configuration. Please contact an administrator."));
            return;
        }

        EconomyProvider provider;
        if (currencyProvider == null) {
            if (providers.size() == 1) {
                provider = providers.get(0);
            } else {
                String defaultProvider = config.getString("settings.providers.default_provider");
                if (defaultProvider != null && !defaultProvider.isEmpty()) {
                    provider = economyManager.getEconomyProviders().get(defaultProvider);
                } else {
                    provider = null;
                }
            }
        } else {
            provider = getProviderByName(currencyProvider);
        }

        if (provider == null) {
            Messages.INVALID_CURRENCY.send(player, "{CURRENCY_TYPES}",
                economyManager.getEconomyProviders().values().stream()
                    .map(p -> p.getDisplayName().toLowerCase())
                    .collect(Collectors.joining(", ")));
            return;
        }

        final EconomyProvider finalProvider = provider;
        final CoinflipGame coinflipGame = new CoinflipGame(player.getUniqueId(), finalProvider.getIdentifier().toUpperCase(), amount);

        final CoinflipCreatedEvent event = new CoinflipCreatedEvent(player, coinflipGame);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return;
        }

        final String withdrawReason = "Coinflip bet placed (" + TextUtil.numberFormat(amount) + " " + finalProvider.getDisplayName() + ")";
        finalProvider.withdrawIfHas(player, (double) amount, withdrawReason).thenAccept(success -> DeluxeCoinflipPlugin.scheduler().runAtEntity(player, task -> {
            if (!success) {
                Messages.INSUFFICIENT_FUNDS.sendCurrency(player, finalProvider.getIdentifier());
                return;
            }

            gameManager.addCoinflipGame(player.getUniqueId(), coinflipGame);

            if (config.getBoolean("settings.broadcast-coinflip-creation")) {
                Messages.COINFLIP_CREATED_BROADCAST.broadcastCurrency(
                    finalProvider.getIdentifier(),
                    "{PLAYER}", player.getName(),
                    "{CURRENCY}", finalProvider.getDisplayName(),
                    "{AMOUNT}", TextUtil.numberFormat(amount),
                    "{AMOUNT_SHORT}", TextUtil.format(amount));
            }

            Messages.CREATED_GAME.sendCurrency(player, finalProvider.getIdentifier(),
                "{CURRENCY}", finalProvider.getDisplayName(),
                "{AMOUNT}", TextUtil.numberFormat(amount),
                "{AMOUNT_SHORT}", TextUtil.format(amount));
        }));
    }

    private EconomyProvider getProviderByName(String name) {
        for (EconomyProvider provider : economyManager.getEconomyProviders().values()) {
            if (name.equalsIgnoreCase(provider.getDisplayName())) {
                return provider;
            }
        }

        return null;
    }
}
