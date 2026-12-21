package me.weishu.kernelsu;

import android.content.pm.PackageInfo;
import android.os.Binder;
import android.os.IBinder;
import android.os.IInterface;
import android.os.Parcel;
import android.os.RemoteException;

import rikka.parcelablelist.ParcelableListSlice;

/**
 * Hand-written Binder IPC interface replacing IKsuInterface.aidl
 * with Root Bridge extensions so KsuService (running as uid=0) can query KernelSU kernel prctl.
 */
public interface IKsuInterface extends IInterface {

    String DESCRIPTOR = "me.weishu.kernelsu.IKsuInterface";

    ParcelableListSlice<PackageInfo> getPackages(int flags) throws RemoteException;

    int getKernelVersion() throws RemoteException;

    boolean isSafeMode() throws RemoteException;

    boolean isLkmMode() throws RemoteException;

    int[] getAllowList() throws RemoteException;

    boolean uidShouldUmount(int uid) throws RemoteException;

    abstract class Stub extends Binder implements IKsuInterface {
        static final int TRANSACTION_getPackages = IBinder.FIRST_CALL_TRANSACTION;
        static final int TRANSACTION_getKernelVersion = IBinder.FIRST_CALL_TRANSACTION + 1;
        static final int TRANSACTION_isSafeMode = IBinder.FIRST_CALL_TRANSACTION + 2;
        static final int TRANSACTION_isLkmMode = IBinder.FIRST_CALL_TRANSACTION + 3;
        static final int TRANSACTION_getAllowList = IBinder.FIRST_CALL_TRANSACTION + 4;
        static final int TRANSACTION_uidShouldUmount = IBinder.FIRST_CALL_TRANSACTION + 5;

        public Stub() {
            this.attachInterface(this, DESCRIPTOR);
        }

        public static IKsuInterface asInterface(IBinder obj) {
            if (obj == null) {
                return null;
            }
            IInterface iin = obj.queryLocalInterface(DESCRIPTOR);
            if (iin instanceof IKsuInterface) {
                return (IKsuInterface) iin;
            }
            return new Proxy(obj);
        }

        @Override
        public IBinder asBinder() {
            return this;
        }

        @Override
        public boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
            if (code == INTERFACE_TRANSACTION) {
                reply.writeString(DESCRIPTOR);
                return true;
            }
            switch (code) {
                case TRANSACTION_getPackages: {
                    data.enforceInterface(DESCRIPTOR);
                    int arg0 = data.readInt();
                    ParcelableListSlice<PackageInfo> result = this.getPackages(arg0);
                    reply.writeNoException();
                    if (result != null) {
                        reply.writeInt(1);
                        result.writeToParcel(reply, android.os.Parcelable.PARCELABLE_WRITE_RETURN_VALUE);
                    } else {
                        reply.writeInt(0);
                    }
                    return true;
                }
                case TRANSACTION_getKernelVersion: {
                    data.enforceInterface(DESCRIPTOR);
                    int result = this.getKernelVersion();
                    reply.writeNoException();
                    reply.writeInt(result);
                    return true;
                }
                case TRANSACTION_isSafeMode: {
                    data.enforceInterface(DESCRIPTOR);
                    boolean result = this.isSafeMode();
                    reply.writeNoException();
                    reply.writeInt(result ? 1 : 0);
                    return true;
                }
                case TRANSACTION_isLkmMode: {
                    data.enforceInterface(DESCRIPTOR);
                    boolean result = this.isLkmMode();
                    reply.writeNoException();
                    reply.writeInt(result ? 1 : 0);
                    return true;
                }
                case TRANSACTION_getAllowList: {
                    data.enforceInterface(DESCRIPTOR);
                    int[] result = this.getAllowList();
                    reply.writeNoException();
                    reply.writeIntArray(result);
                    return true;
                }
                case TRANSACTION_uidShouldUmount: {
                    data.enforceInterface(DESCRIPTOR);
                    int uid = data.readInt();
                    boolean result = this.uidShouldUmount(uid);
                    reply.writeNoException();
                    reply.writeInt(result ? 1 : 0);
                    return true;
                }
                default:
                    return super.onTransact(code, data, reply, flags);
            }
        }

        private static class Proxy implements IKsuInterface {
            private final IBinder mRemote;

            Proxy(IBinder remote) {
                mRemote = remote;
            }

            @Override
            public IBinder asBinder() {
                return mRemote;
            }

            @Override
            @SuppressWarnings("unchecked")
            public ParcelableListSlice<PackageInfo> getPackages(int flags) throws RemoteException {
                Parcel data = Parcel.obtain();
                Parcel reply = Parcel.obtain();
                ParcelableListSlice<PackageInfo> result;
                try {
                    data.writeInterfaceToken(DESCRIPTOR);
                    data.writeInt(flags);
                    mRemote.transact(TRANSACTION_getPackages, data, reply, 0);
                    reply.readException();
                    if (reply.readInt() != 0) {
                        result = (ParcelableListSlice<PackageInfo>) ParcelableListSlice.CREATOR.createFromParcel(reply);
                    } else {
                        result = null;
                    }
                } finally {
                    reply.recycle();
                    data.recycle();
                }
                return result;
            }

            @Override
            public int getKernelVersion() throws RemoteException {
                Parcel data = Parcel.obtain();
                Parcel reply = Parcel.obtain();
                try {
                    data.writeInterfaceToken(DESCRIPTOR);
                    mRemote.transact(TRANSACTION_getKernelVersion, data, reply, 0);
                    reply.readException();
                    return reply.readInt();
                } finally {
                    reply.recycle();
                    data.recycle();
                }
            }

            @Override
            public boolean isSafeMode() throws RemoteException {
                Parcel data = Parcel.obtain();
                Parcel reply = Parcel.obtain();
                try {
                    data.writeInterfaceToken(DESCRIPTOR);
                    mRemote.transact(TRANSACTION_isSafeMode, data, reply, 0);
                    reply.readException();
                    return reply.readInt() != 0;
                } finally {
                    reply.recycle();
                    data.recycle();
                }
            }

            @Override
            public boolean isLkmMode() throws RemoteException {
                Parcel data = Parcel.obtain();
                Parcel reply = Parcel.obtain();
                try {
                    data.writeInterfaceToken(DESCRIPTOR);
                    mRemote.transact(TRANSACTION_isLkmMode, data, reply, 0);
                    reply.readException();
                    return reply.readInt() != 0;
                } finally {
                    reply.recycle();
                    data.recycle();
                }
            }

            @Override
            public int[] getAllowList() throws RemoteException {
                Parcel data = Parcel.obtain();
                Parcel reply = Parcel.obtain();
                try {
                    data.writeInterfaceToken(DESCRIPTOR);
                    mRemote.transact(TRANSACTION_getAllowList, data, reply, 0);
                    reply.readException();
                    int[] arr = reply.createIntArray();
                    return arr != null ? arr : new int[0];
                } finally {
                    reply.recycle();
                    data.recycle();
                }
            }

            @Override
            public boolean uidShouldUmount(int uid) throws RemoteException {
                Parcel data = Parcel.obtain();
                Parcel reply = Parcel.obtain();
                try {
                    data.writeInterfaceToken(DESCRIPTOR);
                    data.writeInt(uid);
                    mRemote.transact(TRANSACTION_uidShouldUmount, data, reply, 0);
                    reply.readException();
                    return reply.readInt() != 0;
                } finally {
                    reply.recycle();
                    data.recycle();
                }
            }
        }
    }
}
