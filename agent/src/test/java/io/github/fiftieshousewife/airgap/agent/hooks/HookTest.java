package io.github.fiftieshousewife.airgap.agent.hooks;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.agent.Kind;
import java.io.File;
import java.net.InetAddress;
import java.net.SocketAddress;
import java.util.Arrays;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.method.MethodList;
import net.bytebuddy.description.type.TypeDescription;
import org.junit.jupiter.api.Test;

class HookTest {

    @Test
    void eachHookHasAnIdAClassMethodsAndAdvice() {
        assertAll(
                () -> assertThat(Arrays.stream(Hook.values()).map(Hook::id)).doesNotHaveDuplicates()
                        .contains("host-lookup-all", "tcp-socket", "tcp-channel", "udp-channel-send", "process",
                                "jndi-name", "jndi-provider", "native-library-by-name", "exit", "halt"),
                () -> assertThat(Hook.values()).allSatisfy(hook -> assertAll(
                        () -> assertThat(hook.getTypeName()).as(hook.id())
                                .matches("(java\\.(net|lang|io|util\\.zip)|javax\\.naming|sun\\.nio\\.(ch|fs)"
                                        + "|sun\\.net\\.www\\.http|jdk\\.internal\\.net\\.http)\\..+"),
                        () -> assertThat(hook.getMethods()).isNotNull(),
                        () -> assertThat(hook.getAdvice().getPackageName()).matches(".*\\.advice(\\.files)?"))));
    }

    @Test
    void knowsTheKindOfCallEachHookCatches() {
        assertAll(
                () -> assertThat(Hook.HOST_LOOKUP_ALL.kind()).isEqualTo(Kind.HOST_LOOKUP),
                () -> assertThat(Hook.TCP_ASYNC.kind()).isEqualTo(Kind.TCP),
                () -> assertThat(Hook.UDP_CHANNEL_SEND.kind()).isEqualTo(Kind.UDP),
                () -> assertThat(Hook.PROCESS.kind()).isEqualTo(Kind.PROCESS),
                () -> assertThat(Hook.JNDI_PROVIDER.kind()).isEqualTo(Kind.JNDI),
                () -> assertThat(Hook.NATIVE_LIBRARY_BY_PATH.kind()).isEqualTo(Kind.NATIVE_LIBRARY),
                () -> assertThat(Hook.FILE_WRITE_STREAM.kind()).isEqualTo(Kind.FILE_WRITE),
                () -> assertThat(Hook.FILE_WRITE_SECURE_MOVE.kind()).isEqualTo(Kind.FILE_WRITE),
                () -> assertThat(Hook.FILE_WRITE_LINK.kind()).isEqualTo(Kind.FILE_WRITE),
                () -> assertThat(Hook.FILE_READ_ZIP_FILE.kind()).isEqualTo(Kind.FILE_READ),
                () -> assertThat(Hook.TCP_SOCKS_PROXY.kind()).isEqualTo(Kind.TCP),
                () -> assertThat(Hook.EXIT.kind()).isEqualTo(Kind.EXIT),
                () -> assertThat(Hook.HALT.kind()).isEqualTo(Kind.EXIT));
    }

    @Test
    void namesEachKindAsTheReportDoes() {
        assertThat(Arrays.stream(Kind.values()).map(Kind::getReportName))
                .containsExactly("host-lookup", "tcp", "udp", "process", "jndi", "native-library", "file-write",
                        "file-read", "exit", "tibco-rv", "unix-socket", "database");
    }

    @Test
    void knowsTheBindHooksOnlyNoteThePortAndApplyEverywhere() {
        assertAll(
                () -> assertThat(Hook.TCP_SERVER_BIND.refuses()).as("only notes the port").isFalse(),
                () -> assertThat(Hook.UDP_CHANNEL_BIND.refuses()).as("only notes the port").isFalse(),
                () -> assertThat(Hook.TCP_ASYNC_SERVER_BIND.appliesHere()).isTrue());
    }

    @Test
    void knowsWhichHooksApplyOnThisJdk() {
        assertAll(
                () -> assertThat(Hook.HOST_LOOKUP_ALL.appliesHere()).isTrue(),
                () -> assertThat(Hook.TCP_SOCKET_ADAPTOR.appliesHere()).as("from JDK 13").isTrue(),
                () -> assertThat(Hook.NATIVE_LIBRARY_FOREIGN_BY_NAME.appliesHere()).as("from JDK 22").isTrue(),
                () -> assertThat(Hook.TCP_HTTP_CLIENT_SEND.appliesHere()).as("from JDK 11").isTrue(),
                () -> assertThat(Hook.TCP_HTTP_CLIENT_TASKS.appliesHere()).isTrue(),
                () -> assertThat(Hook.TCP_HTTP_CLIENT_SEND.refuses()).isFalse(),
                () -> assertThat(Hook.TCP_HTTP_CLIENT_TASKS.refuses()).isFalse(),
                () -> assertThat(Hook.TCP_URL_CONNECTION_PROXY.refuses()).as("checks only behind a proxy").isFalse(),
                () -> assertThat(Hook.TCP_HTTP_CLIENT_PROXY.refuses()).as("checks only behind a proxy").isFalse(),
                () -> assertThat(Hook.TCP_SOCKET.refuses()).isTrue(),
                () -> assertThat(Hook.FILE_WRITE_SECURE_FOLDER.refuses()).as("only notes the folder").isFalse(),
                () -> assertThat(Hook.FILE_WRITE_SECURE_DELETE.refuses()).isTrue(),
                () -> assertThat(Hook.FILE_WRITE_CHANNEL.getTypeName()).as("the default file system's, here")
                        .isEqualTo(File.separatorChar == '\\' ? "sun.nio.fs.WindowsFileSystemProvider"
                                : "sun.nio.fs.UnixFileSystemProvider"),
                () -> assertThat(HookMethods.load("io.github.fiftieshousewife.airgap.agent.NoSuchClass")).isNull(),
                () -> assertThat(HookMethods.load("java.net.InetAddress")).isEqualTo(InetAddress.class));
    }

    // The build's own JDK is a recent one: from JDK 15 a datagram channel's inner connect, and no JDK 8 zip hook.
    @Test
    void picksTheMethodsThatDifferBetweenJdks() {
        assertAll(
                () -> assertThat(Hook.TCP_SOCKS_PROXY.appliesHere()).isTrue(),
                () -> assertThat(Hook.FILE_READ_ZIP_FILE.appliesHere()).as("only on JDK 8").isFalse(),
                () -> assertThat(HookMethods.zipFileReadsNatively()).as("on the build's JDK").isFalse(),
                () -> assertThat(HookMethods.datagramChannelConnect().matches(new MethodDescription.ForLoadedMethod(
                        Class.forName("sun.nio.ch.DatagramChannelImpl").getDeclaredMethod("connect",
                                SocketAddress.class, boolean.class)))).as("from JDK 15").isTrue());
    }

    // The lookup hook is on the one private getAllByName0 every lookup reaches: the one with the most parameters.
    @Test
    void hooksTheJdksInnermostLookup() {
        final MethodList<?> hooked = TypeDescription.ForLoadedType.of(InetAddress.class).getDeclaredMethods()
                .filter(Hook.HOST_LOOKUP_ALL.getMethods());

        assertThat(hooked).singleElement().satisfies(method -> assertAll(
                () -> assertThat(method.getName()).isEqualTo("getAllByName0"),
                () -> assertThat(method.isPrivate()).isTrue(),
                () -> assertThat(method.getParameters().size()).isGreaterThan(1)));
    }
}
