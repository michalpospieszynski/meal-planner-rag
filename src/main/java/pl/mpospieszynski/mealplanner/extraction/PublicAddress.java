package pl.mpospieszynski.mealplanner.extraction;

import java.net.Inet4Address;
import java.net.InetAddress;

/** Odróżnia adresy w internecie od adresów serwera i jego sieci, np. bazy danych. */
final class PublicAddress {

    private PublicAddress() {
    }

    static boolean isPublic(InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isSiteLocalAddress() || address.isMulticastAddress()) {
            return false;
        }
        byte[] bytes = address.getAddress();
        int first = bytes[0] & 0xff;
        int second = bytes[1] & 0xff;
        if (address instanceof Inet4Address) {
            return first != 0 && first < 224
                    && !(first == 100 && second >= 64 && second < 128)
                    && !(first == 192 && second == 0 && bytes[2] == 0)
                    && !(first == 198 && (second == 18 || second == 19));
        }
        // Tylko 2000::/3, bez zakresów, w których można ukryć adres IPv4: 2001::/23 i 2002::/16.
        return (first & 0xe0) == 0x20
                && !(first == 0x20 && second == 0x01 && (bytes[2] & 0xfe) == 0)
                && !(first == 0x20 && second == 0x02);
    }
}
