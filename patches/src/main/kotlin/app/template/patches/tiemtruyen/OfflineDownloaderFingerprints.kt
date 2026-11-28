package app.template.patches.tiemtruyen

import app.morphe.patcher.fingerprint

internal val sendRequestInternalFingerprint = fingerprint {
    custom { method, classDef ->
        classDef.type == "Lcom/facebook/react/modules/network/NetworkingModule;" &&
            method.name == "sendRequestInternal"
    }
}

internal val sendRequestInternalOnResponseFingerprint = fingerprint {
    returns("V")
    parameters("Lokhttp3/Call;", "Lokhttp3/Response;")
    custom { method, classDef ->
        classDef.type == "Lcom/facebook/react/modules/network/NetworkingModule\$sendRequestInternal\$2;" &&
            method.name == "onResponse"
    }
}

internal val shareModuleShareFingerprint = fingerprint {
    returns("V")
    parameters(
        "Lcom/facebook/react/bridge/ReadableMap;",
        "Ljava/lang/String;",
        "Lcom/facebook/react/bridge/Promise;"
    )
    custom { method, classDef ->
        classDef.type == "Lcom/facebook/react/modules/share/ShareModule;" &&
            method.name == "share"
    }
}
