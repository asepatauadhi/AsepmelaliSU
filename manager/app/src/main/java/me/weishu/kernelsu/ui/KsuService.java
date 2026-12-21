package me.weishu.kernelsu.ui;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.IBinder;
import android.os.UserHandle;
import android.os.UserManager;
import android.util.Log;

import androidx.annotation.NonNull;

import com.topjohnwu.superuser.ipc.RootService;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import me.weishu.kernelsu.IKsuInterface;
import me.weishu.kernelsu.Natives;
import rikka.parcelablelist.ParcelableListSlice;

/**
 * RootService running as uid=0.
 * Allows AsepmelaliSU to query KernelSU kernel prctl (version, allowlist, safemode, umount)
 * seamlessly even when installed side-by-side with official KernelSU!
 */
public class KsuService extends RootService {

    private static final String TAG = "AsepKsuService";

    class Stub extends IKsuInterface.Stub {
        @Override
        public ParcelableListSlice<PackageInfo> getPackages(int flags) {
            List<PackageInfo> list = getInstalledPackagesAll(flags);
            Log.i(TAG, "getPackages: " + list.size());
            return new ParcelableListSlice<>(list);
        }

        @Override
        public int getKernelVersion() {
            try {
                return Natives.INSTANCE.getVersion();
            } catch (Throwable t) {
                Log.w(TAG, "getKernelVersion failed", t);
                return -1;
            }
        }

        @Override
        public boolean isSafeMode() {
            try {
                return Natives.INSTANCE.isSafeMode();
            } catch (Throwable t) {
                Log.w(TAG, "isSafeMode failed", t);
                return false;
            }
        }

        @Override
        public boolean isLkmMode() {
            try {
                // Ensure version is queried first so is_lkm static flag in libkernelsu.so is populated
                Natives.INSTANCE.getVersion();
                return Natives.INSTANCE.isLkmMode();
            } catch (Throwable t) {
                Log.w(TAG, "isLkmMode failed", t);
                return false;
            }
        }

        @Override
        public int[] getAllowList() {
            try {
                return Natives.INSTANCE.getAllowList();
            } catch (Throwable t) {
                Log.w(TAG, "getAllowList failed", t);
                return new int[0];
            }
        }

        @Override
        public boolean uidShouldUmount(int uid) {
            try {
                return Natives.INSTANCE.uidShouldUmount(uid);
            } catch (Throwable t) {
                Log.w(TAG, "uidShouldUmount failed", t);
                return false;
            }
        }
    }

    @Override
    public IBinder onBind(@NonNull Intent intent) {
        return new Stub();
    }

    List<Integer> getUserIds() {
        List<Integer> result = new ArrayList<>();
        UserManager um = (UserManager) getSystemService(Context.USER_SERVICE);
        if (um != null) {
            List<UserHandle> userProfiles = um.getUserProfiles();
            for (UserHandle userProfile : userProfiles) {
                result.add(userProfile.hashCode());
            }
        }
        if (result.isEmpty()) {
            result.add(0);
        }
        return result;
    }

    ArrayList<PackageInfo> getInstalledPackagesAll(int flags) {
        ArrayList<PackageInfo> packages = new ArrayList<>();
        for (Integer userId : getUserIds()) {
            packages.addAll(getInstalledPackagesAsUser(flags, userId));
        }
        return packages;
    }

    @SuppressWarnings("unchecked")
    List<PackageInfo> getInstalledPackagesAsUser(int flags, int userId) {
        try {
            PackageManager pm = getPackageManager();
            Method getInstalledPackagesAsUser = pm.getClass().getDeclaredMethod("getInstalledPackagesAsUser", int.class, int.class);
            Object res = getInstalledPackagesAsUser.invoke(pm, flags, userId);
            if (res instanceof List<?>) {
                return (List<PackageInfo>) res;
            }
        } catch (Throwable e) {
            Log.e(TAG, "getInstalledPackagesAsUser err", e);
        }

        return new ArrayList<>();
    }
}
