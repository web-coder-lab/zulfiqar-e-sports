# Termux server — port 8080

Yeh FastAPI sync/admin server Termux par chalta hai. App isi phone par `http://127.0.0.1:8080` se connect hoti hai. Local SQLite server journal hai; app ka Room database device par source of truth rehta hai.

## Install

```bash
pkg update
pkg install python
```

Repo Termux mein clone ya copy karo, phir:

```bash
bash termux/start-server.sh
```

Pehli dafa script `.env` banati hai aur **one-time Owner setup token** print karti hai. Us token ko app mein First-time Owner Setup mein daalo. Owner banne ke baad token rotate/remove kar do.

## App side

1. APK install karo.
2. Settings → Server Connection.
3. URL: `http://127.0.0.1:8080` (default already yahi hai).
4. Save.
5. Admin Login → First-time Owner Setup: setup token + username + password (12+ chars).
6. Phir Owner username/password se login.

Remote HTTPS server use karna ho to Settings mein `https://...` daalo. HTTP sirf `127.0.0.1` aur `localhost` ke liye allowed hai.
