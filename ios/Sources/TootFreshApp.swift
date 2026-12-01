import SwiftUI
import UIKit
import UserNotifications

final class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    let nearby = Nearby()
    func application(_ application: UIApplication, didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        UNUserNotificationCenter.current().delegate = self
        return true
    }
    func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification, withCompletionHandler handler: @escaping (UNNotificationPresentationOptions) -> Void) {
        handler([.banner, .sound, .list])
    }
    func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse, withCompletionHandler completion: @escaping () -> Void) {
        let tab = response.notification.request.content.userInfo["tab"] as? String ?? "menu"
        UserDefaults.standard.set(tab, forKey: "requestedTab")
        NotificationCenter.default.post(name: .init("openTootTab"), object: tab)
        completion()
    }
}
@main @MainActor struct TootFreshApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) var delegate
    @StateObject var store = Store()
    var body: some Scene {
        WindowGroup {
            Home(nearby: delegate.nearby).environmentObject(store).environment(\.layoutDirection, .rightToLeft)
        }
    }
}
@MainActor struct Home: View {
    @EnvironmentObject var store: Store
    @ObservedObject var nearby: Nearby
    @Environment(\.scenePhase) var phase
    @State private var tab = 0
    @State private var search = ""
    @State private var expandedGroup: String? = nil
    func menuGroup(_ p: Product) -> String {
        let n = p.name.lowercased()
        if ["وافل", "وفل", "كريب", "بان كيك", "بانكيك", "كيك", "حلويات", "waffle", "crepe", "pancake", "cake"].contains(where: { n.contains($0) }) { return "الحلويات" }
        if ["قهوة", "إسبريسو", "اسبريسو", "لاتيه", "كابتشينو", "موكا", "امريكانو", "أمريكانو", "coffee", "espresso", "latte", "cappuccino"].contains(where: { n.contains($0) }) { return "القهوة" }
        if ["عصير", "عصائر", "كوكتيل", "سموذي", "ميلك شيك", "موهيتو", "فرابيه", "juice", "smoothie", "cocktail", "shake"].contains(where: { n.contains($0) }) { return "العصائر والمشروبات" }
        if ["آيس", "ايس", "بوظة", "ice cream"].contains(where: { n.contains($0) }) { return "الآيس كريم" }
        return "أصناف أخرى"
    }
    var menuGroups: [String] { [ "الحلويات", "القهوة", "العصائر والمشروبات", "الآيس كريم", "أصناف أخرى" ].filter { group in store.products.contains { menuGroup($0) == group && (search.isEmpty || $0.name.localizedCaseInsensitiveContains(search)) } } }
    @State private var consent = false
    @State private var confirmation = false
    @State private var welcome = ""
    @State private var welcomeVisit: TimeInterval = 0
    func updateWelcome() {
        let now = Date().timeIntervalSince1970
        let defaults = UserDefaults.standard
        let last = defaults.double(forKey: "welcome_last_visit")
        if welcome.isEmpty || now - welcomeVisit >= 86400 {
            welcome = last == 0 ? "أهلاً وسهلاً فيك بعيلة توت فريش، نورتنا!" : now - last >= 172800 ? "اشتقنالك! توت فريش بانتظارك، ومزاجك علينا." : "نورتنا من جديد، دايماً بنسعد بشوفتك."
            welcomeVisit = now
        }
        defaults.set(now, forKey: "welcome_last_visit")
    }
    let accent = Color(red: 0.40, green: 0.11, blue: 0.33)
    var body: some View {
        TabView(selection: $tab) {
            NavigationStack { menu }.tabItem { Label("المنيو", systemImage: "cup.and.saucer") }.tag(0)
            NavigationStack { basket }.tabItem { Label("السلة", systemImage: "cart") }.tag(1)
            NavigationStack { history }.tabItem { Label("طلباتي", systemImage: "list.clipboard") }.tag(2)
            NavigationStack { account }.tabItem { Label("حسابي", systemImage: "person.crop.circle") }.tag(3)
        }
        .tint(accent)
        .task { if store.products.isEmpty { await store.load() } }
        .task(id: phase) {
            guard phase == .active else { return }
            updateWelcome()
            while !Task.isCancelled {
                await store.sync()
                try? await Task.sleep(nanoseconds: 8_000_000_000)
            }
        }
        .onAppear {
            if let t = UserDefaults.standard.string(forKey: "requestedTab") { tab = t == "orders" ? 2 : 0; UserDefaults.standard.removeObject(forKey: "requestedTab") }
        }
        .onReceive(NotificationCenter.default.publisher(for: .init("openTootTab"))) { n in
            tab = n.object as? String == "orders" ? 2 : 0
            UserDefaults.standard.removeObject(forKey: "requestedTab")
        }
    }
    var errorView: some View {
        Group { if !store.error.isEmpty { Text(store.error).foregroundStyle(.red).font(.footnote) } }
    }
    var menu: some View {
        List {
            Section {
                VStack(alignment: .leading, spacing: 8) {
                    Text("TOOT FRESH").font(.largeTitle.bold()).foregroundStyle(accent)
                    Text("قهوة • حلويات • عصائر").font(.headline)
                    Text("أهلاً بك في توت فريش").font(.headline)
                    Text(welcome).foregroundStyle(accent)
                    Text("شكراً لاختيارك توت فريش").foregroundStyle(.secondary)
                    Text("اختار اللي بتحبه واطلبه مباشرة من التطبيق.").foregroundStyle(.secondary)
                }.padding(.vertical, 12)
                errorView
                if store.products.isEmpty {
                    if store.loading { ProgressView("جارٍ تحميل المنيو") }
                    Button("إعادة تحميل المنيو") { Task { await store.load() } }
                }
            }
            ForEach(menuGroups, id: \.self) { group in
                Section {
                    Button { expandedGroup = expandedGroup == group ? nil : group } label: {
                        HStack { Text(group).font(.headline); Spacer(); Image(systemName: expandedGroup == group || !search.isEmpty ? "chevron.up" : "chevron.down") }
                    }.buttonStyle(.plain)
                    if expandedGroup == group || !search.isEmpty {
                    ForEach(store.products.filter { menuGroup($0) == group && (search.isEmpty || $0.name.localizedCaseInsensitiveContains(search)) }) { p in
                    HStack {
                        VStack(alignment: .leading) {
                            Text(p.name).font(.headline)
                            Text(API.money(p.variants[0].fils) + (p.variants.count > 1 ? " • أحجام" : "")).font(.subheadline).foregroundStyle(.secondary)
                        }
                        Spacer()
                        Menu {
                            ForEach(p.variants) { v in
                                Button((v.label.isEmpty ? "" : v.label + " — ") + API.money(v.fils)) { store.add(p, v) }
                            }
                        } label: { Image(systemName: "plus.circle.fill").font(.title2).accessibilityLabel("إضافة " + p.name) }
                        .disabled(store.busy)
                    }.padding(.vertical, 5)
                    }
                    }
                }
            }
        }
        .navigationTitle("المنيو").searchable(text: $search, prompt: "ابحث عن صنف")
        .refreshable { await store.load() }
    }
    var basket: some View {
        Form {
            Section("مشترياتك") {
                if store.cart.isEmpty { Text("السلة فارغة"); Button("تصفح المنيو") { tab = 0 } }
                ForEach(store.cart) { line in
                    VStack(alignment: .leading) {
                        Text(line.product.name + " " + line.variant.label)
                        HStack {
                            Text(API.money(line.variant.fils * line.quantity))
                            Spacer()
                            Button { store.change(line.id, by: -1) } label: { Image(systemName: "minus.circle") }.buttonStyle(.borderless)
                            Text(String(line.quantity))
                            Button { store.change(line.id, by: 1) } label: { Image(systemName: "plus.circle") }.buttonStyle(.borderless)
                        }.disabled(store.busy)
                    }
                }
            }
            if !store.cart.isEmpty {
                Section("بيانات الطلب") {
                    TextField("الاسم", text: $store.name).textContentType(.name)
                    TextField("رقم الهاتف", text: $store.phone).keyboardType(.phonePad).textContentType(.telephoneNumber)
                    Picker("طريقة الاستلام / منطقة التوصيل", selection: $store.area) {
                        ForEach(store.areas) { a in Text(a.name + " — " + API.money(a.fee)).tag(a.id) }
                    }.pickerStyle(.menu)
                    if store.area != "pickup" { TextField("العنوان وأقرب معلم", text: $store.address) }
                }.disabled(store.busy)
                Section("الإجمالي") {
                    LabeledContent("الأصناف", value: API.money(store.gross))
                    LabeledContent("خصم الولاء", value: API.money(store.gross - store.subtotal))
                    LabeledContent("التوصيل", value: API.money(store.fee))
                    LabeledContent("المجموع", value: API.money(store.subtotal + store.fee)).font(.headline)
                    errorView
                    if store.pending { Text("يوجد طلب معلق بانتظار الموافقة").font(.footnote) }
                    Button(store.busy ? "جارٍ الإرسال…" : "إرسال الطلب للمحل") { confirmation = true }
                        .disabled(!store.ready || store.busy || store.pending)
                }
            }
        }.navigationTitle("السلة")
        .alert("تأكيد الطلب", isPresented: $confirmation) {
            Button("إلغاء", role: .cancel) {}
            Button("إرسال") { Task { if await store.send() { tab = 2 } } }
        } message: { Text("إجمالي الطلب: " + API.money(store.subtotal + store.fee)) }
    }
    var history: some View {
        List {
            errorView
            if store.orders.isEmpty { Text("لا توجد طلبات حتى الآن") }
            ForEach(store.orders) { o in
                VStack(alignment: .leading, spacing: 8) {
                    Text(o.label).font(.headline).foregroundStyle(accent)
                    Text("#" + String(o.id.prefix(8)) + " • " + API.money(o.total)).font(.subheadline)
                    ForEach(Array(o.items.enumerated()), id: \.offset) { pair in Text(pair.element).font(.footnote) }
                    if !o.destination.isEmpty { LabeledContent("طريقة الاستلام / المنطقة", value: o.destination) }
                    if !o.deliveryAddress.isEmpty { LabeledContent("العنوان", value: o.deliveryAddress) }
                    if let fee = o.deliveryFee {
                        LabeledContent("الأصناف بعد الخصم", value: API.money(o.total - fee))
                        LabeledContent("التوصيل", value: API.money(fee))
                    }
                    LabeledContent("الإجمالي", value: API.money(o.total))
                    if o.stage == "preparing" && o.eta > 0 {
                        TimelineView(.periodic(from: .now, by: 1)) { context in
                            let remaining = max(0, Int(o.eta / 1000 - context.date.timeIntervalSince1970 - store.serverOffset))
                            Text(remaining > 0 ? String(format: "المتبقي %02d:%02d", remaining / 60, remaining % 60) : "انتهى الوقت المتوقع — راجع حالة الطلب").font(.headline)
                        }
                    }
                }.padding(.vertical, 8)
            }
        }.navigationTitle("طلباتي").refreshable { await store.sync() }
    }
    func openReview() {
        if let url = URL(string: "https://search.google.com/local/writereview?placeid=ChIJ09eOTQD1GxURxpyX5MRzoUA") { UIApplication.shared.open(url) }
    }
    var account: some View {
        Form {
            Section("رأيك يهمنا") {
                Text("شاركنا تجربتك مع توت فريش")
                HStack {
                    ForEach(1...5, id: \.self) { rating in
                        Button { openReview() } label: {
                            Image(systemName: "star.fill")
                                .font(.title)
                                .foregroundStyle(.orange)
                                .frame(maxWidth: .infinity, minHeight: 44)
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel("فتح تقييم Google — " + String(rating) + " نجوم")
                    }
                }.environment(\.layoutDirection, .leftToRight)
                Button("قيّمنا على Google") { openReview() }
            }
            Section("بطاقة الولاء") {
                HStack { ForEach(0..<5, id: \.self) { i in Image(systemName: i < store.stars ? "star.fill" : "star").foregroundStyle(.orange).font(.title) } }
                Text(String(store.stars) + " / 5 نجوم")
                Text(store.stars == 5 ? "طلب المكافأة التالي وفق نظام المحل" : "كل طلب مؤكد يضيف نجمة")
                Text(store.memberID.isEmpty ? "جارٍ تسجيل العضوية" : "عضوية " + store.memberID).font(.footnote)
            }
            Section("تنبيهات الطلبات") {
                Toggle("تنبيهات حالة الطلب", isOn: Binding(get: { store.orderNotices }, set: { value in Task { await store.toggleNotices(value) } }))
                Text("تعمل تنبيهات الطلبات عند تحديث الحالة داخل التطبيق. الإرسال الفوري بالخلفية غير متاح في هذه النسخة.").font(.footnote)
            }
            Section("توت فريش قريب منك") {
                Text(nearby.status).foregroundStyle(nearby.active ? Color.green : Color.secondary)
                Text("اختياري: مراقبة دخول نطاق 150 مترًا من المحل على الجهاز، حتى عند إغلاق التطبيق بشكل عادي. لا يُرسل موقعك إلى الخادم.").font(.footnote)
                Button("تفعيل تنبيه الاقتراب") { consent = true }
                Button("إيقاف تنبيه الاقتراب", role: .destructive) { nearby.disable() }
                Button("اختبار إشعار الاقتراب") { Task { await nearby.test() } }
                Button("إعدادات الصلاحيات") { if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) } }
            }
            Section { Text("TOOT FRESH iOS • 2.0.0 Beta").font(.footnote); errorView }
        }.navigationTitle("حسابي")
        .alert("تفعيل تنبيه اختياري", isPresented: $consent) {
            Button("ليس الآن", role: .cancel) {}
            Button("موافق") { Task { await nearby.enable() } }
        } message: { Text("أوافق على استخدام الموقع الدقيق في الخلفية لإرسال تذكير تسويقي عند الاقتراب من المحل. يمكنني إيقافه في أي وقت.") }
    }
}
