package app.mounir.prayer;

import android.content.Context;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Looper;

/** Reads the device position from the platform location service, nothing else. */
public final class Loc {

    private Loc() {
    }

    public static void request(final Context context) {
        try {
            LocationManager lm = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
            if (lm == null) {
                return;
            }
            Location best = null;
            for (String provider : lm.getProviders(true)) {
                Location last = lm.getLastKnownLocation(provider);
                if (last != null && (best == null || last.getTime() > best.getTime())) {
                    best = last;
                }
            }
            if (best != null) {
                Prefs.saveFix(context, best.getLatitude(), best.getLongitude());
            }
            LocationListener listener = new LocationListener() {
                @Override
                public void onLocationChanged(Location location) {
                    Prefs.saveFix(context, location.getLatitude(), location.getLongitude());
                }

                @Override
                public void onProviderDisabled(String provider) {
                }

                @Override
                public void onProviderEnabled(String provider) {
                }

                @Override
                public void onStatusChanged(String provider, int status, Bundle extras) {
                }
            };
            for (String provider : lm.getProviders(true)) {
                if (LocationManager.GPS_PROVIDER.equals(provider)
                        || LocationManager.NETWORK_PROVIDER.equals(provider)) {
                    lm.requestSingleUpdate(provider, listener, Looper.getMainLooper());
                }
            }
        } catch (Exception ignored) {
            // no permission yet, or no provider: the chosen city stays in use
        }
    }
}
