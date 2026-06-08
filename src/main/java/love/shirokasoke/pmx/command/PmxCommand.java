package love.shirokasoke.pmx.command;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;

import love.shirokasoke.pmx.client.PlayerModelManager;
import love.shirokasoke.pmx.model.ModelRepository;

/**
 * /mmd 命令 — 客户端独占 MMD 模型管理。
 *
 * /mmd select <name> 选择 EntityPlayer/ 下的模型
 * /mmd select default 恢复原版皮肤
 * /mmd list 列出可用模型
 * /mmd reload 提示重载方式
 */
public class PmxCommand extends CommandBase {

    private static final List<String> SUB_COMMANDS = new ArrayList<>();
    static {
        SUB_COMMANDS.add("select");
        SUB_COMMANDS.add("list");
        SUB_COMMANDS.add("reload");
    }

    @Override
    public String getCommandName() {
        return "mmd";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/mmd <select|list|reload> [name]";
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (args.length == 0) {
            sendUsage(sender);
            return;
        }

        String sub = args[0].toLowerCase();

        switch (sub) {
            case "select":
                handleSelect(sender, args);
                break;
            case "list":
                handleList(sender);
                break;
            case "reload":
                handleReload(sender);
                break;
            default:
                sendError(sender, "Unknown sub-command: " + sub);
                sendUsage(sender);
                break;
        }
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public boolean canCommandSenderUseCommand(ICommandSender sender) {
        return true;
    }

    @Override
    public List<String> addTabCompletionOptions(ICommandSender sender, String[] args) {
        if (args.length == 1) {
            return getListOfStringsMatchingLastWord(args, SUB_COMMANDS.toArray(new String[0]));
        }
        if (args.length == 2 && "select".equals(args[0].toLowerCase())) {
            List<String> names = scanPlayerModelNames();
            names.add(0, "default");
            return getListOfStringsMatchingLastWord(args, names.toArray(new String[0]));
        }
        return null;
    }

    private void handleSelect(ICommandSender sender, String[] args) {
        // Client-only command: always targets the local player
        EntityPlayer player = Minecraft.getMinecraft().thePlayer;
        if (player == null) return;

        if (args.length < 2) {
            sendError(sender, "Usage: /mmd select <name|default>");
            return;
        }

        String modelName = args[1];

        if ("default".equalsIgnoreCase(modelName)) {
            PlayerModelManager.setModel(player.getUniqueID(), null);
            sendSuccess(sender, "Reset to vanilla skin.");
            return;
        }

        // Verify model exists on disk
        List<String> available = scanPlayerModelNames();
        boolean found = false;
        for (String name : available) {
            if (name.equalsIgnoreCase(modelName)) {
                modelName = name; // Preserve correct casing
                found = true;
                break;
            }
        }

        if (!found) {
            sendError(sender, "Model '" + modelName + "' not found in 3d-skin/EntityPlayer/");
            sendInfo(sender, "Use /mmd list to see available models.");
            return;
        }

        PlayerModelManager.setModel(player.getUniqueID(), modelName);
        sendSuccess(sender, "Selected model: " + modelName);
    }

    private void handleList(ICommandSender sender) {
        List<String> names = scanPlayerModelNames();

        if (names.isEmpty()) {
            sendInfo(sender, "No MMD models found in 3d-skin/EntityPlayer/");
            sendInfo(sender, "Place .pmx files in: .minecraft/3d-skin/EntityPlayer/<name>/");
            return;
        }

        sendSuccess(sender, "=== Available Models (" + names.size() + ") ===");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < names.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(names.get(i));
        }
        sendInfo(sender, sb.toString());
    }

    private void handleReload(ICommandSender sender) {
        sendSuccess(sender, "Press R key or restart to reload models from 3d-skin/");
    }

    private static List<String> scanPlayerModelNames() {
        List<String> names = new ArrayList<>();
        List<String> scanned = ModelRepository.scanAvailableModels();
        for (String path : scanned) {
            if (path.startsWith(ModelRepository.PLAYER_MODEL_DIR + "/")) {
                int idx = path.lastIndexOf('/');
                names.add(idx >= 0 ? path.substring(idx + 1) : path);
            }
        }
        return names;
    }

    private void sendSuccess(ICommandSender sender, String msg) {
        sender.addChatMessage(
            new ChatComponentText(EnumChatFormatting.GREEN + "[MMD] " + EnumChatFormatting.RESET + msg));
    }

    private void sendError(ICommandSender sender, String msg) {
        sender
            .addChatMessage(new ChatComponentText(EnumChatFormatting.RED + "[MMD] " + EnumChatFormatting.RESET + msg));
    }

    private void sendInfo(ICommandSender sender, String msg) {
        sender.addChatMessage(new ChatComponentText(EnumChatFormatting.GRAY + msg));
    }

    private void sendUsage(ICommandSender sender) {
        sendInfo(sender, "Usage:");
        sendInfo(sender, "  /mmd select <name>  - Select MMD model");
        sendInfo(sender, "  /mmd select default - Reset to vanilla");
        sendInfo(sender, "  /mmd list           - List available models");
        sendInfo(sender, "  /mmd reload         - Show reload info");
    }
}
