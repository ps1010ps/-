import time
import random
import requests
from wx4py import WeChatClient, AsyncCallbackHandler, MessageEvent

SPRING_BOOT_URL = "http://localhost:8080/api/bot/reply"
RATE_LIMIT_SECONDS = 10
MIN_UIA_TREE_NODES = 5

group_last_reply = {}


def can_reply(group_name):
    now = time.time()
    last = group_last_reply.get(group_name, 0)
    if now - last < RATE_LIMIT_SECONDS:
        return False
    group_last_reply[group_name] = now
    return True


def get_reply(group_name, from_name, text, is_at_me=False):
    try:
        res = requests.post(SPRING_BOOT_URL, json={
            "groupName": group_name,
            "fromName": from_name,
            "text": text,
            "isAtMe": is_at_me
        }, timeout=30)
        return res.json().get("reply", "")
    except Exception as e:
        print(f"[错误] 调用 API 失败: {e}")
        return ""


def handle_message(event: MessageEvent) -> str:
    group_name = event.group
    from_name = event.group_nickname or "群成员"
    text = event.content

    if not can_reply(group_name):
        print(f"[限流] 群 {group_name} 冷却中，跳过")
        return ""

    print(f"[触发] 群: {group_name}, 发送者: {from_name}, 内容: {text}")

    reply = get_reply(group_name, from_name, text, event.is_at_me)
    if not reply:
        return ""

    delay = random.uniform(1, 3)
    print(f"[回复] 延迟 {delay:.1f}s 后发送: {reply}")
    time.sleep(delay)

    return reply


def count_uia_nodes(ctrl, max_depth=4, limit=20):
    count = 0
    stack = [(ctrl, 0)]

    while stack:
        node, depth = stack.pop()
        count += 1
        if count >= limit:
            return count
        if depth >= max_depth:
            continue

        try:
            children = node.GetChildren()
        except Exception:
            children = []

        for child in children or []:
            stack.append((child, depth + 1))

    return count


def check_wechat_uia_health(wx):
    try:
        root = wx.window.uia.root
        node_count = count_uia_nodes(root)
    except Exception as e:
        print(f"❌ 无法读取微信 UIAutomation 控件树: {e}")
        return False

    if node_count >= MIN_UIA_TREE_NODES:
        return True

    print("\n❌ 微信窗口已连接，但辅助功能控件树未正确加载。")
    print(f"当前仅检测到 {node_count} 个 UIA 节点，后续通常会表现为“未找到搜索框”或“打开群聊失败”。")
    print("\n建议按下面顺序处理后再重试：")
    print("1. 完全退出微信，不要只最小化到系统托盘。")
    print("2. 如有残留进程，结束 Weixin.exe 和 WeChatAppEx.exe。")
    print("3. 重新打开微信并进入主界面，保持主窗口可见。")
    print("4. 手动点开一次目标群聊，确保它出现在左侧最近会话列表。")
    print("5. 重新运行 bot.py。")
    return False


def ensure_healthy_wechat_connection(wx):
    if not wx.connect():
        print("❌ 连接微信失败，请确保微信已登录并在前台显示")
        return False

    if check_wechat_uia_health(wx):
        return True

    print("\n⚠️ 检测到微信 UIA 控件树异常，尝试自动重启微信并重新连接一次...")
    try:
        wx.window._restart_and_reconnect()
    except Exception as e:
        print(f"⚠️ 自动重启微信失败: {e}")
        return False

    if check_wechat_uia_health(wx):
        print("✅ 微信辅助功能环境已恢复，继续启动监听。")
        return True

    return False


def print_open_group_help(group_name, error):
    print(f"\n❌ 打开群聊失败: {group_name}")
    print(f"原因: {error}")
    print("\n常见原因：")
    print("1. 微信辅助功能树没有正确加载，导致搜索框无法识别。")
    print("2. 目标群聊不在左侧最近会话列表，自动搜索又失败。")
    print("3. 微信窗口被遮挡、最小化，或当前不在正常主界面。")
    print("\n建议处理：")
    print("1. 保持微信主窗口在前台可见。")
    print("2. 手动打开一次目标群聊，再重新运行脚本。")
    print("3. 如果仍失败，完全退出并重启微信后再试。")


def main():
    print("======= 启动微信群聊机器人 =======")
    print("触发条件: 所有群消息（由 AI 自主判断是否值得回复）")
    print(f"限流规则: 同一群 {RATE_LIMIT_SECONDS} 秒内最多触发1次 AI 判断")
    print("延迟发送: 1~3秒随机延迟")
    print("===================================\n")

    group_input = input("请输入要监听的群名（多个群用逗号分隔，例如：摸鱼群,技术交流群）: ").strip()
    if not group_input:
        print("❌ 群名不能为空")
        return

    groups = [g.strip() for g in group_input.split(",") if g.strip()]
    print(f"\n监听群列表: {groups}")

    wx = WeChatClient()
    if not ensure_healthy_wechat_connection(wx):
        return

    print(f"✅ 已连接微信，开始监听 {len(groups)} 个群...")
    wx.window.activate()
    time.sleep(0.5)

    try:
        wx.process_groups(groups, AsyncCallbackHandler(handle_message, auto_reply=True), block=True)
    except RuntimeError as e:
        message = str(e)
        if message.startswith("打开群聊失败: "):
            print_open_group_help(message.replace("打开群聊失败: ", "", 1), message)
            return
        print(f"❌ 启动监听失败: {message}")
    except Exception as e:
        print(f"❌ 监听异常退出: {e}")


if __name__ == "__main__":
    main()
