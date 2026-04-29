import time
import random
import requests
from wx4py import WeChatClient, AsyncCallbackHandler, MessageEvent

SPRING_BOOT_URL = "http://localhost:8080/api/bot/reply"
RATE_LIMIT_SECONDS = 10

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
    if not wx.connect():
        print("❌ 连接微信失败，请确保微信已登录并在前台显示")
        return

    print(f"✅ 已连接微信，开始监听 {len(groups)} 个群...")
    wx.process_groups(groups, AsyncCallbackHandler(handle_message, auto_reply=True), block=True)


if __name__ == "__main__":
    main()
