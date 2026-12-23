package com.scalp

// محرك تداول ورقي: مفيش أي أوامر حقيقية
class Engine {
    private val fee = 0.001          // 0.1% لكل جهة
    private val sl = 0.0025
    private val tp = 0.0045
    private val riskPerTrade = 0.005 // 0.5% من الرصيد
    var balance = 1000.0; private set
    private var qty = 0.0
    private var entry = 0.0
    private var cost = 0.0
    private var openedAt = 0L
    private var cooldownUntil = 0L
    private var trades = 0
    private var wins = 0
    private val mids = ArrayDeque<Pair<Long, Double>>()

    /** bids و asks: قائمة (سعر، كمية) مرتبة من الأفضل */
    fun onBook(bids: List<Pair<Double, Double>>, asks: List<Pair<Double, Double>>, now: Long): String {
        if (bids.isEmpty() || asks.isEmpty()) return "دفتر أوامر فاضي"
        val bid = bids[0].first
        val ask = asks[0].first
        val mid = (bid + ask) / 2
        mids.addLast(now to mid)
        while (now - mids.first().first > 5000) mids.removeFirst()

        val bidDepth = bids.sumOf { it.first * it.second }
        val askDepth = asks.sumOf { it.first * it.second }
        val imbalance = bidDepth / (bidDepth + askDepth)
        val spread = (ask - bid) / mid
        val move = mid / mids.first().second - 1

        if (qty > 0) {
            val change = bid / entry - 1
            if (change <= -sl || change >= tp || now - openedAt > 120_000) close(bid, now)
        } else if (now > cooldownUntil && balance > 950.0 &&   // وقف يومي/للجلسة: -5%
            spread < 0.0003 && bidDepth > 50_000 && askDepth > 50_000 &&
            imbalance > 0.7 && move > 0.0005) {
            val size = minOf(balance * riskPerTrade / (sl + 2 * fee), balance / (1 + fee))
            val room = asks[0].first * asks[0].second
            if (size <= room) {          // منعديش أول مستوى سيولة = مفيش انزلاق متوقع
                entry = ask; qty = size / ask; cost = size * (1 + fee)
                balance -= cost; openedAt = now
            }
        }
        return "السعر: %.2f\nالسبريد: %.4f%%\nضغط الشراء: %.0f%%\nالرصيد المتاح: %.2f\nصفقة مفتوحة: %s\nصفقات: %d | رابحة: %d".format(
            mid, spread * 100, imbalance * 100, balance, if (qty > 0) "%.2f".format(entry) else "لا", trades, wins)
    }

    private fun close(price: Double, now: Long) {
        val proceeds = qty * price * (1 - fee)
        balance += proceeds
        trades++
        if (proceeds > cost) wins++
        qty = 0.0
        cooldownUntil = now + 30_000
    }
}
