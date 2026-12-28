import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public class FinTrackServer {
    private static double balance = 12500.00;

    public static void main(String[] args) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);

        server.createContext("/", exchange -> {
            if (!exchange.getRequestURI().getPath().equals("/")) {
                send(exchange, 404, "text/plain", "Not found");
                return;
            }
            send(exchange, 200, "text/html; charset=UTF-8", HTML);
        });

        server.createContext("/api/account", exchange -> {
            if (!exchange.getRequestMethod().equalsIgnoreCase("GET")) {
                send(exchange, 405, "text/plain", "Method not allowed");
                return;
            }
            send(exchange, 200, "application/json",
                    String.format("{\"balance\":%.2f}", balance));
        });

        server.createContext("/api/deposit", exchange -> handleTransaction(exchange, true));
        server.createContext("/api/withdraw", exchange -> handleTransaction(exchange, false));

        server.start();
        System.out.println("FinTrack is running at http://localhost:8080");
    }

    private static synchronized void handleTransaction(HttpExchange exchange, boolean deposit)
            throws IOException {
        if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
            send(exchange, 405, "text/plain", "Method not allowed");
            return;
        }

        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        Map<String, String> form = parseForm(body);
        double amount;

        try {
            amount = Double.parseDouble(form.getOrDefault("amount", "0"));
        } catch (NumberFormatException e) {
            amount = 0;
        }

        if (!Double.isFinite(amount) || amount <= 0) {
            send(exchange, 400, "application/json", "{\"message\":\"Enter a valid amount.\"}");
            return;
        }

        if (!deposit && amount > balance) {
            send(exchange, 400, "application/json", "{\"message\":\"Insufficient demo balance.\"}");
            return;
        }

        balance += deposit ? amount : -amount;
        String message = deposit ? "Deposit successful." : "Withdrawal successful.";
        send(exchange, 200, "application/json",
                String.format("{\"message\":\"%s\",\"balance\":%.2f}", message, balance));
    }

    private static Map<String, String> parseForm(String body) {
        Map<String, String> result = new HashMap<>();
        for (String pair : body.split("&")) {
            String[] parts = pair.split("=", 2);
            if (parts.length == 2) {
                result.put(URLDecoder.decode(parts[0], StandardCharsets.UTF_8),
                           URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
            }
        }
        return result;
    }

    private static void send(HttpExchange exchange, int status, String contentType, String body)
            throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private static final String HTML = """
        <!DOCTYPE html>
        <html lang="en">
        <head>
          <meta charset="UTF-8">
          <meta name="viewport" content="width=device-width, initial-scale=1.0">
          <title>FinTrack | Banking Simulator</title>
          <style>
            * { box-sizing: border-box; }
            body { margin: 0; font-family: Arial, sans-serif; background: #f2f5fa; color: #172033; }
            header { background: #102b50; color: white; padding: 22px 7%; display: flex;
                     justify-content: space-between; align-items: center; }
            header h1 { margin: 0; letter-spacing: 1px; }
            header span { color: #a9c7ef; font-size: 13px; }
            main { max-width: 1000px; margin: 38px auto; padding: 0 20px; }
            .welcome { margin-bottom: 24px; }
            .welcome h2 { margin-bottom: 6px; }
            .welcome p { color: #64748b; margin-top: 0; }
            .grid { display: grid; grid-template-columns: repeat(auto-fit,minmax(250px,1fr)); gap: 18px; }
            .card { background: white; border-radius: 16px; padding: 24px;
                    box-shadow: 0 8px 25px #19375b12; }
            .balance { background: linear-gradient(120deg,#12345c,#1c65a5); color: white; }
            .balance small { color: #c5d9f1; }
            .amount { font-size: 34px; font-weight: bold; margin: 12px 0; }
            label { display: block; margin: 15px 0 7px; font-weight: bold; font-size: 14px; }
            input { width: 100%; padding: 12px; border: 1px solid #cbd5e1; border-radius: 8px; font-size: 16px; }
            button { margin-top: 14px; border: 0; padding: 12px 18px; border-radius: 8px;
                     background: #1765a5; color: white; font-weight: bold; cursor: pointer; }
            button:hover { background: #104b7e; }
            .status { min-height: 22px; margin-top: 12px; font-size: 14px; color: #17633a; }
            .note { margin-top: 22px; color: #64748b; font-size: 12px; }
            footer { text-align: center; color: #718096; padding: 28px; font-size: 12px; }
          </style>
        </head>
        <body>
          <header><h1>FinTrack</h1><span>MODULAR BANKING OPERATIONS SIMULATOR</span></header>
          <main>
            <section class="welcome">
              <h2>Welcome to your dashboard</h2>
              <p>Manage your demo account and view simulated transactions.</p>
            </section>
            <section class="grid">
              <div class="card balance">
                <small>DEMO ACCOUNT BALANCE</small>
                <div class="amount" id="balance">₹12,500.00</div>
                <small>Account: FT-10001</small>
              </div>
              <div class="card">
                <h3>Deposit money</h3>
                <label for="depositAmount">Amount (₹)</label>
                <input id="depositAmount" type="number" min="0.01" step="0.01" placeholder="Enter amount">
                <button onclick="transact('deposit')">Deposit</button>
              </div>
              <div class="card">
                <h3>Withdraw money</h3>
                <label for="withdrawAmount">Amount (₹)</label>
                <input id="withdrawAmount" type="number" min="0.01" step="0.01" placeholder="Enter amount">
                <button onclick="transact('withdraw')">Withdraw</button>
              </div>
            </section>
            <div class="status" id="status" role="status"></div>
            <p class="note">College project demo only. This sample uses temporary in-memory data;
            the balance resets when the Java server restarts. It is not connected to a real bank.</p>
          </main>
          <footer>FinTrack • Banking Operations Simulator</footer>
          <script>
            const money = value => new Intl.NumberFormat('en-IN', {
              style: 'currency', currency: 'INR'
            }).format(value);

            async function refreshBalance() {
              const response = await fetch('/api/account');
              const data = await response.json();
              document.getElementById('balance').textContent = money(data.balance);
            }

            async function transact(type) {
              const input = document.getElementById(type + 'Amount');
              const status = document.getElementById('status');
              const amount = input.value;
              if (!amount || Number(amount) <= 0) {
                status.style.color = '#b42318';
                status.textContent = 'Please enter an amount greater than zero.';
                return;
              }
              const response = await fetch('/api/' + type, {
                method: 'POST',
                headers: {'Content-Type': 'application/x-www-form-urlencoded'},
                body: new URLSearchParams({amount})
              });
              const data = await response.json();
              status.style.color = response.ok ? '#17633a' : '#b42318';
              status.textContent = data.message;
              if (response.ok) {
                input.value = '';
                document.getElementById('balance').textContent = money(data.balance);
              }
            }
            refreshBalance();
          </script>
        </body>
        </html>
        """;
}
