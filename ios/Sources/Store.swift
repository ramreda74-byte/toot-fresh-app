import Foundation
import SwiftUI
import Security
import UserNotifications
import OneSignalFramework

struct Variant: Identifiable, Hashable {
    var price: String
    var label: String
    var id: String { price }
    var fils: Int { Int(((Double(price) ?? 0) * 1000).rounded()) }
}
struct Product: Identifiable {
    let id: String
    let name: String
    let variants: [Variant]
}
struct CartLine: Identifiable {
    let product: Product
    let variant: Variant
    var quantity: Int = 1
    var id: String { product.id + ":" + variant.id }
}
struct StoreFailure: LocalizedError {
    let message: String
    var errorDescription: String? { message }
}
struct Area: Identifiable {
    let id: String
    let name: String
    let fee: Int
}
struct Order: Identifiable {
    let id: String
    let status: String
    let stage: String
    let total: Int
    let eta: Double
    let items: [String]
    var label: String {
        switch status {
        case "pending": return "بانتظار موافقة المحل"
        case "rejected": return "تم رفض الطلب"
        case "approved":
            switch stage {
            case "preparing": return "قيد التجهيز"
            case "ready": return "طلبك جاهز"
            case "out": return "خرج للتوصيل"
            case "delivered": return "تم التسليم"
            default: return "تم قبول الطلب"
            }
        default: return status
        }
    }
    var state: String { status + "/" + stage }
}
enum Keychain {
    static let service = "jo.tootfresh.ios.membership"
    static var query: [String: Any] { [kSecClass as String: kSecClassGenericPassword, kSecAttrService as String: service, kSecAttrAccount as String: "member"] }
    static func read() -> String? {
        var q = query
        q[kSecReturnData as String] = true
        q[kSecMatchLimit as String] = kSecMatchLimitOne
        var item: CFTypeRef?
        guard SecItemCopyMatching(q as CFDictionary, &item) == errSecSuccess, let data = item as? Data else { return nil }
        return String(data: data, encoding: .utf8)
    }
    static func write(_ value: String) throws {
        let data = Data(value.utf8)
        let status = SecItemUpdate(query as CFDictionary, [kSecValueData as String: data] as CFDictionary)
        if status == errSecSuccess { return }
        guard status == errSecItemNotFound else { throw StoreFailure(message: "تعذر حفظ العضوية") }
        var q = query
        q[kSecValueData as String] = data
        q[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        guard SecItemAdd(q as CFDictionary, nil) == errSecSuccess else { throw StoreFailure(message: "تعذر حفظ العضوية") }
    }
}
enum API {
    static let root = URL(string: "https://toot-fresh-menu.pages.dev/")!
    static func get(_ path: String, token: String = "", body: [String: Any]? = nil) async throws -> [String: Any] {
        var req = URLRequest(url: root.appendingPathComponent("api").appendingPathComponent(path))
        req.timeoutInterval = 20
        req.cachePolicy = .reloadIgnoringLocalCacheData
        req.setValue("application/json", forHTTPHeaderField: "Accept")
        if !token.isEmpty { req.setValue("Bearer " + token, forHTTPHeaderField: "Authorization") }
        if let body = body {
            req.httpMethod = "POST"
            req.setValue("application/json", forHTTPHeaderField: "Content-Type")
            req.httpBody = try JSONSerialization.data(withJSONObject: body)
        }
        let (data, response) = try await URLSession.shared.data(for: req)
        let code = (response as? HTTPURLResponse)?.statusCode ?? 0
        guard let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { throw StoreFailure(message: "استجابة غير صالحة من الخادم") }
        guard (200..<300).contains(code) else { throw StoreFailure(message: json["error"] as? String ?? "HTTP " + String(code)) }
        return json
    }
    static func number(_ value: Any?) -> Int { (value as? NSNumber)?.intValue ?? Int(value as? String ?? "") ?? 0 }
    static func money(_ fils: Int) -> String { String(format: "%.2f د.أ", Double(fils) / 1000) }
    static func matches(_ pattern: String, _ text: String) -> [[String]] {
        guard let regex = try? NSRegularExpression(pattern: pattern, options: [.dotMatchesLineSeparators, .caseInsensitive]) else { return [] }
        return regex.matches(in: text, range: NSRange(text.startIndex..., in: text)).map { match in
            (0..<match.numberOfRanges).map { n in Range(match.range(at: n), in: text).map { String(text[$0]) } ?? "" }
        }
    }
    static func attr(_ key: String, _ tag: String) -> String {
        matches("(?:^|\\s)" + NSRegularExpression.escapedPattern(for: key) + "\\s*=\\s*\"([^\"]*)\"", tag).first?[1] ?? ""
    }
    static func decode(_ s: String) -> String {
        s.replacingOccurrences(of: "&amp;", with: "&").replacingOccurrences(of: "&quot;", with: "\"").replacingOccurrences(of: "&#39;", with: "'").replacingOccurrences(of: "&lt;", with: "<").replacingOccurrences(of: "&gt;", with: ">")
    }
    static func parse(_ html: String) -> [Product] {
        var seen = Set<String>()
        return matches(#"<div\b([^>]*\bclass="[^"]*\btf-product-actions\b[^"]*"[^>]*)>(.*?)</div>"#, html).compactMap { row in
            let tag = row[1], id = attr("data-product", tag), name = decode(attr("data-name", tag))
            guard !id.isEmpty, !name.isEmpty, !seen.contains(id) else { return nil }
            var variants = matches(#"<option\b([^>]*)>(.*?)</option>"#, row[2]).compactMap { option -> Variant? in
                let p = attr("value", option[1])
                guard let amount = Double(p), amount.isFinite, amount >= 0, amount < 1000 else { return nil }
                return Variant(price: p, label: decode(attr("data-label", option[1])))
            }
            let p = attr("data-price", tag)
            if variants.isEmpty, let amount = Double(p), amount.isFinite, amount >= 0, amount < 1000 { variants = [Variant(price: p, label: "")] }
            guard !variants.isEmpty else { return nil }
            seen.insert(id)
            return Product(id: id, name: name, variants: variants)
        }
    }
    static func catalog() async throws -> [Product] {
        var request = URLRequest(url: root)
        request.timeoutInterval = 25
        request.cachePolicy = .reloadIgnoringLocalCacheData
        let (data, response) = try await URLSession.shared.data(for: request)
        guard (response as? HTTPURLResponse)?.statusCode == 200, data.count < 12_000_000, let html = String(data: data, encoding: .utf8) else { throw StoreFailure(message: "تعذر تحميل المنيو") }
        let products = parse(html)
        guard !products.isEmpty else { throw StoreFailure(message: "لم يتم العثور على قائمة المنتجات") }
        return products
    }
}
@MainActor final class Store: ObservableObject {
    @Published var products: [Product] = []
    @Published var cart: [CartLine] = []
    @Published var orders: [Order] = []
    @Published var areas: [Area] = []
    @Published var stars = 0
    @Published var memberID = ""
    @Published var area = "pickup"
    @Published var name = ""
    @Published var phone = ""
    @Published var address = ""
    @Published var error = ""
    @Published var busy = false
    @Published var ready = false
    @Published var loading = false
    @Published var serverOffset: Double = 0
    @Published var orderNotices = UserDefaults.standard.bool(forKey: "orderNotices")
    @Published private(set) var pushReady = false
    private var pushSubscriptionID: String? {
        guard orderNotices, OneSignal.User.pushSubscription.optedIn,
              let id = OneSignal.User.pushSubscription.id, UUID(uuidString: id) != nil,
              let deviceToken = OneSignal.User.pushSubscription.token, !deviceToken.isEmpty else { return nil }
        return id
    }
    private var token = Keychain.read() ?? ""
    private var syncing = false
    private var requestID: String?
    private var requestSignature: Data?
    var gross: Int { cart.reduce(0) { $0 + $1.quantity * $1.variant.fils } }
    var subtotal: Int { stars == 5 ? 0 : gross }
    var fee: Int { areas.first { $0.id == area }?.fee ?? 0 }
    var pending: Bool { orders.contains { $0.status == "pending" } }
    func load() async {
        guard !loading else { return }
        loading = true
        defer { loading = false }
        do { products = try await API.catalog() } catch { self.error = error.localizedDescription }
        await sync()
    }
    func sync() async {
        guard !syncing, !busy else { return }
        pushReady = pushSubscriptionID != nil
        syncing = true
        defer { syncing = false }
        do {
            if token.isEmpty {
                let registration = try await API.get("register", body: [:])
                guard let t = registration["token"] as? String, !t.isEmpty else { throw StoreFailure(message: "تعذر تسجيل العضوية") }
                try Keychain.write(t)
                token = t
            }
            let m = try await API.get("me", token: token)
            let f = try await API.get("delivery", token: token)
            stars = API.number(m["stars"])
            memberID = m["id"] as? String ?? ""
            serverOffset = (m["server_now"] as? NSNumber).map { $0.doubleValue / 1000 - Date().timeIntervalSince1970 } ?? 0
            let delivery = f["enabled"] as? Bool ?? false
            let a = f["areas"] as? [String: [String: Any]] ?? [:]
            areas = a.compactMap { key, value in
                guard value["enabled"] as? Bool == true, key == "pickup" || delivery else { return nil }
                return Area(id: key, name: value["name"] as? String ?? key, fee: API.number(value["fee"]))
            }.sorted { $0.id == "pickup" && $1.id != "pickup" || ($0.id != "pickup" && $1.id != "pickup" && $0.name < $1.name) }
            if !areas.contains(where: { $0.id == area }), let first = areas.first { area = first.id }
            let raw = m["orders"] as? [[String: Any]] ?? []
            let updated: [Order] = raw.compactMap { o in
                guard let id = o["id"] as? String else { return nil }
                let d = o["details"] as? [String: Any] ?? [:]
                var items = o["items"] as? [[String: Any]] ?? []
                if let s = o["items"] as? String, let data = s.data(using: .utf8) { items = (try? JSONSerialization.jsonObject(with: data) as? [[String: Any]]) ?? [] }
                let total = (API.number(o["reward"]) == 1 ? 0 : API.number(o["total"] ?? d["subtotal"])) + API.number(d["delivery_fee"])
                return Order(id: id, status: o["status"] as? String ?? "", stage: d["stage"] as? String ?? "", total: total, eta: (d["eta_at"] as? NSNumber)?.doubleValue ?? 0, items: items.map { String(API.number($0["qty"])) + " × " + ($0["name"] as? String ?? "") })
            }
            for o in updated {
                let key = "state." + o.id
                let old = UserDefaults.standard.string(forKey: key)
                if orderNotices, let old = old, old != o.state, o.status != "pending", !(pushReady && UserDefaults.standard.bool(forKey: "pushOrder." + o.id)) {
                    let c = UNMutableNotificationContent()
                    c.title = "TOOT FRESH"
                    if o.stage == "ready" {
                        c.body = "طلبك جاهز! صحتين وعافية، شكرًا لاختيارك توت فريش. بنستناك تزورنا قريب."
                    } else if o.stage == "delivered" {
                        c.body = "تم تسليم طلبك. صحتين وعافية، بنستناك مرة ثانية قريب!"
                    } else if o.stage == "preparing", o.eta > 0 {
                        let minutes = max(0, Int(ceil((o.eta / 1000 - Date().timeIntervalSince1970 - serverOffset) / 60)))
                        c.body = minutes > 0 ? "تم قبول طلبك. مدة التجهيز المتبقية تقريبًا \(minutes) دقيقة. أهلًا وسهلًا فيك!" : "انتهى وقت التجهيز المتوقع — راجع حالة الطلب."
                    } else { c.body = o.label }
                    c.sound = .default
                    c.userInfo = ["tab": "orders"]
                    try? await UNUserNotificationCenter.current().add(UNNotificationRequest(identifier: key, content: c, trigger: nil))
                }
                UserDefaults.standard.set(o.state, forKey: key)
            }
            orders = updated
            ready = !areas.isEmpty
            self.error = ""
        } catch { ready = false; self.error = error.localizedDescription }
    }
    func add(_ p: Product, _ v: Variant) {
        guard !busy else { return }
        let id = p.id + ":" + v.id
        if let i = cart.firstIndex(where: { $0.id == id }) { cart[i].quantity = min(20, cart[i].quantity + 1) }
        else if cart.count < 50 { cart.append(CartLine(product: p, variant: v)) }
    }
    func change(_ id: String, by n: Int) {
        guard !busy, let i = cart.firstIndex(where: { $0.id == id }) else { return }
        cart[i].quantity = min(20, cart[i].quantity + n)
        if cart[i].quantity <= 0 { cart.remove(at: i) }
    }
    func send() async -> Bool {
        guard ready, !busy, !pending, !cart.isEmpty, areas.contains(where: { $0.id == area }) else { return false }
        let n = name.trimmingCharacters(in: .whitespacesAndNewlines)
        let p = phone.replacingOccurrences(of: #"[\s()\-]"#, with: "", options: .regularExpression)
        let a = address.trimmingCharacters(in: .whitespacesAndNewlines)
        guard n.count >= 2, p.range(of: #"^(07[0-9]{8}|\+9627[0-9]{8}|009627[0-9]{8})$"#, options: .regularExpression) != nil, area == "pickup" || a.count >= 5 else { error = "أدخل الاسم ورقم هاتف أردني والعنوان عند التوصيل"; return false }
        busy = true
        if orderNotices && pushSubscriptionID == nil {
            OneSignal.User.pushSubscription.optIn()
            for _ in 0..<20 {
                if pushSubscriptionID != nil { break }
                try? await Task.sleep(nanoseconds: 500_000_000)
                if Task.isCancelled { busy = false; return false }
            }
            guard pushSubscriptionID != nil else { busy = false; error = "لم يكتمل تسجيل إشعارات الجهاز. تحقق من الإنترنت والصلاحيات أو اختر المتابعة دون الإشعارات من إدارة التفعيل."; return false }
        }
        let subscription = pushSubscriptionID
        pushReady = subscription != nil
        var body: [String: Any] = ["items": cart.map { ["product": $0.product.id, "price": $0.variant.price, "qty": $0.quantity] }, "customer_name": n, "phone": p, "address": area == "pickup" ? "" : a, "area": area, "quoted_fee": fee, "quoted_subtotal": subtotal, "push_id": subscription.map { $0 as Any } ?? NSNull()]
        let signature = try? JSONSerialization.data(withJSONObject: body, options: [.sortedKeys])
        if requestID == nil || signature != requestSignature { requestID = UUID().uuidString.lowercased(); requestSignature = signature }
        body["id"] = requestID!
        do {
            _ = try await API.get("order", token: token, body: body)
            UserDefaults.standard.set("pending/", forKey: "state." + requestID!)
            UserDefaults.standard.set(subscription != nil, forKey: "pushOrder." + requestID!)
            cart.removeAll(); requestID = nil; requestSignature = nil; busy = false
            await sync()
            return true
        } catch { busy = false; await sync(); self.error = error.localizedDescription; return false }
    }
    func toggleNotices(_ value: Bool) async {
        if value {
            orderNotices = (try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .badge, .sound])) ?? false
        } else { orderNotices = false }
        if orderNotices { OneSignal.User.pushSubscription.optIn() } else { OneSignal.User.pushSubscription.optOut() }
        pushReady = pushSubscriptionID != nil
        UserDefaults.standard.set(orderNotices, forKey: "orderNotices")
    }
}
