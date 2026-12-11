package android.os;

/**
 * Test-only stand-in. TAK-X carries Android's Parcelable in a jar this
 * build doesn't use, and its GeoPoint implements it, so the tests need
 * something by this name to load GeoPoint. Never part of the plugin jar.
 */
public interface Parcelable {
    int describeContents();

    void writeToParcel(Parcel dest, int flags);

    interface Creator<T> {
        T createFromParcel(Parcel source);

        T[] newArray(int size);
    }
}
