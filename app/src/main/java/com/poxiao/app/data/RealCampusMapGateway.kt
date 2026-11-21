package com.poxiao.app.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import kotlinx.coroutines.delay

class RealCampusMapGateway(private val context: Context) : CampusMapGateway {

    @SuppressLint("MissingPermission")
    override suspend fun locateMe(): CampusLocation {
        // 尝试获取真实的 GPS 定位
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        
        if (locationManager != null) {
            val providers = locationManager.getProviders(true)
            var bestLocation: Location? = null
            
            for (provider in providers) {
                val l = locationManager.getLastKnownLocation(provider) ?: continue
                if (bestLocation == null || l.accuracy < bestLocation.accuracy) {
                    bestLocation = l
                }
            }

            if (bestLocation != null) {
                return CampusLocation(
                    id = "real-gps",
                    name = "当前精确位置",
                    latitude = bestLocation.latitude,
                    longitude = bestLocation.longitude,
                )
            }
        }

        // 如果获取不到定位权限或GPS未开启，兜底返回哈工深中心坐标
        delay(1000)
        return CampusLocation(
            id = "fallback-location",
            name = "哈尔滨工业大学(深圳)",
            latitude = 22.5833,
            longitude = 113.9701,
        )
    }

    override suspend fun searchNearbyUsers(): List<CampusLocation> {
        delay(800)
        return listOf(
            CampusLocation("info-1", "信息楼", 22.5840, 113.9710),
            CampusLocation("lib-1", "图书馆", 22.5820, 113.9690),
        )
    }

    override suspend fun buildRoute(destination: CampusLocation): String {
        delay(500)
        return "正在为您规划前往 ${destination.name} 的最佳路线..."
    }
}
