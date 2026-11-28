package app.template.patches.tiemtruyen

import app.morphe.patcher.fingerprint

internal val sendRequestInternalFingerprint = fingerprint {
    definingClass("Lcom/facebook/react/modules/network/NetworkingModule;")
    name("sendRequestInternal")
}

internal val sendRequestInternalOnResponseFingerprint = fingerprint {
    definingClass("Lcom/facebook/react/modules/network/NetworkingModule\$sendRequestInternal\$2;")
    name("onResponse")
    parameters("Lokhttp3/Call;", "Lokhttp3/Response;")
    returns("V")
}

internal val shareModuleShareFingerprint = fingerprint {
    definingClass("Lcom/facebook/react/modules/share/ShareModule;")
    name("share")
    parameters(
        "Lcom/facebook/react/bridge/ReadableMap;",
        "Ljava/lang/String;",
        "Lcom/facebook/react/bridge/Promise;"
    )
    returns("V")
}
