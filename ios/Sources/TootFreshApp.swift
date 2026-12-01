import SwiftUI
import UIKit
import UserNotifications
import OneSignalFramework

final class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    let nearby = Nearby()
    func application(_ application: UIApplication, didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        UNUserNotificationCenter.current().delegate = self
        OneSignal.initialize("bc1f0643-2dfb-473f-ba92-950d01940805", withLaunchOptions: launchOptions)
        if !UserDefaults.standard.bool(forKey: "orderNotices") { OneSignal.User.pushSubscription.optOut() }
        return true
    }
    func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification, withCompletionHandler handler: @escaping (UNNotificationPresentationOptions) -> Void) {
        handler([.banner, .sound, .list])
    }
    func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse, withCompletionHandler completion: @escaping () -> Void) {
        let tab = response.notification.request.content.userInfo["tab"] as? String ?? "orders"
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
    @State private var consent = false
    @State private var welcomeNotice = false
    @AppStorage("unifiedNoticeIntroV1") private var welcomeSeen = false
    @AppStorage("marketingNotices") private var marketingNotices = false
    @State private var confirmation = false
    let accent = Color(red: 0.40, green: 0.11, blue: 0.33)
    var body: some View {
        TabView(selection: $tab) {
            NavigationStack { menu }.tabItem { Label("المنيو", systemImage: "cup.and.saucer") }.tag(0)
            NavigationStack { basket }.tabItem { Label("السلة", systemImage: "cart") }.tag(1)
            NavigationStack { history }.tabItem { Label("طلباتي", systemImage: "list.clipboard") }.tag(2)
            NavigationStack { account }.tabItem { Label("حسابي", systemImage: "person.crop.circle") }.tag(3)
        }
        .tint(accent)
        .safeAreaInset(edge: .top) {
            Button { consent = true } label: {
                Label(store.orderNotices ? "الإشعارات — إدارة التفعيل" : "تفعيل الإشعارات", systemImage: "bell.badge")
                    .frame(maxWidth: .infinity).padding(9)
            }.buttonStyle(.borderedProminent).padding(.horizontal).background(.regularMaterial)
        }
        .confirmationDialog("إشعارات توت فريش", isPresented: $consent, titleVisibility: .visible) {
            Button("تفعيل كل الإشعارات") { Task { await enableAllNotices() } }
            Button("الطلبات فقط") { disableMarketing(); Task { await store.toggleNotices(true) } }
            Button("إيقاف الكل", role: .destructive) { disableMarketing(); Task { await store.toggleNotices(false) } }
            Button("إعدادات الصلاحيات") { if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) } }
            Button("إلغاء", role: .cancel) {}
        } message: {
            Text("تفعيل الكل يشمل تذكيرًا كل يومين ومراقبة الموقع الدقيق بالخلفية ضمن 150 مترًا دون إرساله للخادم. تنبيهات الطلبات تصل عبر الخادم عند اكتمال تسجيل الجهاز في OneSignal. " + nearby.status)
        }
        .alert("تفعيل الإشعارات", isPresented: $welcomeNotice) {
            Button("تفعيل كل الإشعارات") { Task { await enableAllNotices() } }
            Button("ليس الآن", role: .cancel) {}
        } message: {
            Text("خليك قريب من توت فريش! فعّل تذكير اشتقنالك كل يومين وتنبيه الاقتراب ضمن 150 مترًا. اسمح بالإشعارات ثم اختر الموقع الدقيق والسماح دائمًا عند طلب النظام. لا نرسل موقعك للخادم، والتفعيل اختياري. تنبيهات الطلبات تصل عبر الخادم بعد تسجيل الجهاز.")
        }
        .task { if store.products.isEmpty { await store.load() } }
        .task(id: phase) {
            guard phase == .active else { return }
            while !Task.isCancelled {
                await store.sync()
                try? await Task.sleep(nanoseconds: 8_000_000_000)
            }
        }
        .onAppear {
            if !welcomeSeen {
                welcomeSeen = true
                if !(store.orderNotices && marketingNotices && nearby.active) { welcomeNotice = true }
            }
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
                    Text("اختار اللي بتحبه واطلبه مباشرة من التطبيق.").foregroundStyle(.secondary)
                }.padding(.vertical, 12)
                errorView
                if store.products.isEmpty {
                    if store.loading { ProgressView("جارٍ تحميل المنيو") }
                    Button("إعادة تحميل المنيو") { Task { await store.load() } }
                }
            }
            Section("الأصناف") {
                ForEach(store.products.filter { search.isEmpty || $0.name.localizedCaseInsensitiveContains(search) }) { p in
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
                    Picker("منطقة الاستلام", selection: $store.area) {
                        ForEach(store.areas) { a in Text(a.name + " — " + API.money(a.fee)).tag(a.id) }
                    }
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
    var account: some View {
        Form {
            Section("بطاقة الولاء") {
                HStack { ForEach(0..<5, id: \.self) { i in Image(systemName: i < store.stars ? "star.fill" : "star").foregroundStyle(.orange).font(.title) } }
                Text(String(store.stars) + " / 5 نجوم")
                Text(store.stars == 5 ? "طلب المكافأة التالي وفق نظام المحل" : "كل طلب مؤكد يضيف نجمة")
                Text(store.memberID.isEmpty ? "جارٍ تسجيل العضوية" : "عضوية " + store.memberID).font(.footnote)
            }
            Section("حالة إشعارات الطلبات") {
                Text(store.orderNotices ? (store.pushReady ? "الجهاز مسجل لاستقبال إشعارات الطلبات" : "بانتظار تسجيل الجهاز في خدمة الإشعارات") : "الإشعارات غير مفعلة").font(.footnote)
            }
            Section("رأيك يهمنا") {
                Text("شارك تجربتك على صفحة توت فريش الرسمية في Google Maps. اختر المراجعات ثم كتابة مراجعة. تقييمك اختياري ومستقل عن الطلبات وبطاقة الولاء.").font(.subheadline)
                if let url = URL(string: "https://maps.app.goo.gl/W7uU8GSzWqeJCnQy9") {
                    Link(destination: url) {
                        Label("قيّمنا على Google Maps", systemImage: "star.bubble")
                    }.font(.headline)
                }
            }
            Section { Text("TOOT FRESH iOS • 2.1.7 Beta").font(.footnote); errorView }
        }.navigationTitle("حسابي")
    }
    private func enableAllNotices() async {
        await store.toggleNotices(true)
        guard store.orderNotices else { return }
        let content = UNMutableNotificationContent()
        content.title = "اشتقنالك!"
        content.body = "حلّي يومك مع توت فريش. بنستناك!"
        content.sound = .default
        content.userInfo = ["tab": "menu"]
        let request = UNNotificationRequest(identifier: "toot-reminder-3-days", content: content, trigger: UNTimeIntervalNotificationTrigger(timeInterval: 2 * 24 * 60 * 60, repeats: true))
        do {
            try await UNUserNotificationCenter.current().add(request)
            marketingNotices = true
        } catch {
            marketingNotices = false
        }
        await nearby.enable()
    }
    private func disableMarketing() {
        marketingNotices = false
        UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: ["toot-reminder-3-days"])
        UNUserNotificationCenter.current().removeDeliveredNotifications(withIdentifiers: ["toot-reminder-3-days"])
        nearby.disable()
    }
}
