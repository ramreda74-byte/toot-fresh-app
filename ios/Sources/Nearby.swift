import Foundation
import CoreLocation
import UserNotifications
import UIKit
import SwiftUI

final class Nearby: NSObject, ObservableObject, CLLocationManagerDelegate {
    @Published private(set) var status = "غير مفعّل"
    @Published private(set) var active = false
    private let manager = CLLocationManager()
    private let defaults = UserDefaults.standard
    private let regionID = "toot-fresh-150"
    private var coordinate: CLLocationCoordinate2D?
    private var enabling = false
    private var requestAlwaysAfterForeground = false
    override init() {
        super.init()
        manager.delegate = self
        if defaults.bool(forKey: "nearbyOptIn"), manager.authorizationStatus == .authorizedAlways {
            active = manager.monitoredRegions.contains { $0.identifier == regionID }
            status = active ? "مفعّل — نطاق 150 مترًا" : "أعد تفعيل التنبيه"
        }
    }
    @MainActor func enable() async {
        guard !enabling else { return }
        enabling = true
        defer { enabling = false }
        do {
            guard CLLocationManager.isMonitoringAvailable(for: CLCircularRegion.self) else { throw StoreFailure(message: "هذا الجهاز لا يدعم مراقبة النطاق") }
            let config = try await API.get("nearby-config")
            guard config["configured"] as? Bool == true, let lat = config["latitude"] as? Double, let lon = config["longitude"] as? Double else { throw StoreFailure(message: "لم يحدد المحل إحداثياته بعد") }
            let point = CLLocationCoordinate2D(latitude: lat, longitude: lon)
            guard CLLocationCoordinate2DIsValid(point) else { throw StoreFailure(message: "إحداثيات المحل غير صالحة") }
            let granted = try await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound, .badge])
            guard granted else { throw StoreFailure(message: "فعّل الإشعارات من إعدادات iPhone") }
            coordinate = point
            defaults.set(true, forKey: "nearbyOptIn")
            switch manager.authorizationStatus {
            case .notDetermined:
                status = "اسمح بالموقع أثناء الاستخدام أولًا، ثم اختر السماح دائمًا"
                requestAlwaysAfterForeground = true
                manager.requestWhenInUseAuthorization()
            case .authorizedWhenInUse:
                requestAlwaysAfterForeground = false
                status = "يلزم السماح بالموقع دائمًا"
                manager.requestAlwaysAuthorization()
            case .authorizedAlways: register()
            default: status = "فعّل إذن الموقع من إعدادات iPhone"
            }
        } catch { status = error.localizedDescription }
    }
    private func register() {
        guard defaults.bool(forKey: "nearbyOptIn"), let point = coordinate, manager.authorizationStatus == .authorizedAlways else { return }
        guard manager.accuracyAuthorization == .fullAccuracy else { status = "فعّل الموقع الدقيق من الإعدادات"; return }
        for r in manager.monitoredRegions where r.identifier == regionID { manager.stopMonitoring(for: r) }
        let region = CLCircularRegion(center: point, radius: 150, identifier: regionID)
        region.notifyOnEntry = true
        region.notifyOnExit = false
        manager.startMonitoring(for: region)
        status = "جارٍ تسجيل نطاق المحل"
    }
    func disable() {
        defaults.set(false, forKey: "nearbyOptIn")
        for region in manager.monitoredRegions where region.identifier == regionID { manager.stopMonitoring(for: region) }
        requestAlwaysAfterForeground = false
        active = false; coordinate = nil; status = "غير مفعّل"
        UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: ["nearby-enter"])
    }
    func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        guard defaults.bool(forKey: "nearbyOptIn") else { return }
        switch manager.authorizationStatus {
        case .authorizedAlways:
            if coordinate != nil { register() }
            else { active = manager.monitoredRegions.contains { $0.identifier == regionID }; status = active ? "مفعّل — نطاق 150 مترًا" : "أعد تفعيل التنبيه" }
        case .authorizedWhenInUse:
            active = false
            if requestAlwaysAfterForeground {
                requestAlwaysAfterForeground = false
                status = "يلزم السماح بالموقع دائمًا"
                manager.requestAlwaysAuthorization()
            } else {
                status = "اختر السماح دائمًا من إعدادات الموقع إذا لم يظهر الطلب"
            }
        case .denied, .restricted:
            requestAlwaysAfterForeground = false
            active = false; status = "إذن الموقع غير متاح"
        default: break
        }
    }
    func locationManager(_ manager: CLLocationManager, didStartMonitoringFor region: CLRegion) {
        guard region.identifier == regionID, defaults.bool(forKey: "nearbyOptIn") else { return }
        active = true; status = "مفعّل — نطاق 150 مترًا"
        manager.requestState(for: region)
    }
    func locationManager(_ manager: CLLocationManager, monitoringDidFailFor region: CLRegion?, withError error: Error) {
        active = false; status = "تعذر تسجيل نطاق المحل: " + error.localizedDescription
    }
    func locationManager(_ manager: CLLocationManager, didEnterRegion region: CLRegion) {
        if region.identifier == regionID { notify(test: false) }
    }
    func locationManager(_ manager: CLLocationManager, didDetermineState state: CLRegionState, for region: CLRegion) {
        if region.identifier == regionID, state == .inside { notify(test: false) }
    }
    func notify(test: Bool) {
        if !test {
            guard defaults.bool(forKey: "nearbyOptIn"), manager.authorizationStatus == .authorizedAlways else { return }
            let now = Date().timeIntervalSince1970
            let last = defaults.double(forKey: "nearbyLast")
            guard last == 0 || now - last >= 6 * 3600 else { return }
            defaults.set(now, forKey: "nearbyLast")
        }
        let content = UNMutableNotificationContent()
        content.title = "توت فريش قريب منك" + (test ? " — اختبار" : "")
        content.body = "قريب علينا؟ مرّ علينا وخذ قهوتك المفضلة ودلّل حالك بأشهى الحلويات. بنستناك!"
        content.sound = .default
        content.userInfo = ["tab": "menu"]
        UNUserNotificationCenter.current().add(UNNotificationRequest(identifier: test ? "nearby-test" : "nearby-enter", content: content, trigger: nil)) { error in
            if error != nil && !test { self.defaults.removeObject(forKey: "nearbyLast") }
        }
    }
    @MainActor func test() async {
        let granted = (try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound])) ?? false
        if granted { notify(test: true) } else { status = "اسمح بالإشعارات أولًا" }
    }
}
