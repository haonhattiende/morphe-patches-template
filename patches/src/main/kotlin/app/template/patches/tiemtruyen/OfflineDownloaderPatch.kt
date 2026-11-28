package app.template.patches.tiemtruyen

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

@Suppress("unused")
val offlineDownloaderPatch = bytecodePatch(
    name = "Offline Downloader & Network Trace",
    description = "Chặn nút Share để tải truyện offline, kèm bắt AuthHeader và log NetworkTrace."
) {
    compatibleWith(COMPATIBILITY_TIEMTRUYEN)

    // Đảm bảo bạn đã đóng gói các class helper (OfflineDownloader, AuthHeaderCache, NetworkTrace) vào file extension này
    extendWith("extensions/tiemtruyen.mpe")

    execute {
        // 1 & 2. Hook NetworkingModule.sendRequestInternal
        sendRequestInternalFingerprint.method.apply {
            val insns = instructions

            // Tìm vị trí gọi Request$Builder;->headers(Headers)
            val headersIndex = insns.indexOfFirst { insn ->
                val ref = (insn as? ReferenceInstruction)?.reference as? MethodReference
                ref?.definingClass == "Lokhttp3/Request\$Builder;" && ref.name == "headers"
            }
            check(headersIndex != -1) { "Không tìm thấy lệnh gọi Request\$Builder;->headers" }
            val headersReg = (insns[headersIndex] as FiveRegisterInstruction).registerD

            // Tìm vị trí gọi OkHttpClient;->newCall(Request)
            val newCallIndex = instructions.indexOfFirst { insn ->
                val ref = (insn as? ReferenceInstruction)?.reference as? MethodReference
                ref?.definingClass == "Lokhttp3/OkHttpClient;" && ref.name == "newCall"
            }
            check(newCallIndex != -1) { "Không tìm thấy lệnh gọi OkHttpClient;->newCall" }
            val reqReg = (instructions[newCallIndex] as FiveRegisterInstruction).registerD

            // Chèn logRequest trước newCall (chèn từ dưới lên để không lệch index của headersIndex)
            addInstructions(
                newCallIndex,
                """
                    invoke-virtual {v$reqReg}, Lokhttp3/Request;->method()Ljava/lang/String;
                    move-result-object v10
                    invoke-virtual {v$reqReg}, Lokhttp3/Request;->url()Lokhttp3/HttpUrl;
                    move-result-object v11
                    invoke-virtual {v11}, Lokhttp3/HttpUrl;->toString()Ljava/lang/String;
                    move-result-object v11
                    invoke-virtual {v$reqReg}, Lokhttp3/Request;->headers()Lokhttp3/Headers;
                    move-result-object v12
                    invoke-virtual {v$reqReg}, Lokhttp3/Request;->body()Lokhttp3/RequestBody;
                    move-result-object v13
                    invoke-static {v10, v11, v12, v13}, Lcom/facebook/react/modules/network/NetworkTrace;->logRequest(Ljava/lang/String;Ljava/lang/String;Lokhttp3/Headers;Lokhttp3/RequestBody;)V
                """.trimIndent()
            )

            // Chèn captureFromHeaders trước Builder;->headers
            addInstructions(
                headersIndex,
                """
                    invoke-static {v$headersReg}, Lcom/tiemtruyen/helper/AuthHeaderCache;->captureFromHeaders(Lokhttp3/Headers;)V
                """.trimIndent()
            )
        }

        // 3. Hook NetworkingModule$sendRequestInternal$2.onResponse
        sendRequestInternalOnResponseFingerprint.method.apply {
            val responseReceivedIndex = instructions.indexOfFirst { insn ->
                val ref = (insn as? ReferenceInstruction)?.reference as? MethodReference
                ref?.definingClass == "Lcom/facebook/react/modules/network/ResponseUtil;" &&
                    ref.name == "onResponseReceived"
            }
            check(responseReceivedIndex != -1) { "Không tìm thấy ResponseUtil;->onResponseReceived" }

            addInstructions(
                responseReceivedIndex + 1,
                """
                    invoke-virtual {p2}, Lokhttp3/Response;->-deprecated_request()Lokhttp3/Request;
                    move-result-object p1
                    invoke-virtual {p1}, Lokhttp3/Request;->-deprecated_url()Lokhttp3/HttpUrl;
                    move-result-object v0
                    invoke-virtual {v0}, Lokhttp3/HttpUrl;->toString()Ljava/lang/String;
                    move-result-object v0
                    invoke-virtual {p1}, Lokhttp3/Request;->-deprecated_method()Ljava/lang/String;
                    move-result-object p1
                    invoke-virtual {p2}, Lokhttp3/Response;->-deprecated_code()I
                    move-result v1
                    invoke-virtual {p2}, Lokhttp3/Response;->-deprecated_headers()Lokhttp3/Headers;
                    move-result-object v2
                    const/16 v3, 0x96
                    invoke-static {p2, v3}, Lcom/facebook/react/modules/network/NetworkTrace;->peekResponseBodyPreview(Lokhttp3/Response;I)Ljava/lang/String;
                    move-result-object v3
                    invoke-static {v0, p1, v1, v2, v3}, Lcom/facebook/react/modules/network/NetworkTrace;->logResponse(Ljava/lang/String;Ljava/lang/String;ILokhttp3/Headers;Ljava/lang/String;)V
                """.trimIndent()
            )
        }

        // 4. Thay thế thân hàm ShareModule.share (chèn ở đầu hàm + return-void)
        shareModuleShareFingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x0
                invoke-interface {p3, v0}, Lcom/facebook/react/bridge/Promise;->resolve(Ljava/lang/Object;)V

                if-nez p1, :cond_7
                return-void

                :cond_7
                const-string v0, "message"
                invoke-interface {p1, v0}, Lcom/facebook/react/bridge/ReadableMap;->hasKey(Ljava/lang/String;)Z
                move-result v1
                if-eqz v1, :cond_26

                invoke-interface {p1, v0}, Lcom/facebook/react/bridge/ReadableMap;->getString(Ljava/lang/String;)Ljava/lang/String;
                move-result-object v0
                if-eqz v0, :cond_26

                const-string/jumbo v1, "truyen-[a-zA-Z0-9-]+"
                invoke-static {v1}, Ljava/util/regex/Pattern;->compile(Ljava/lang/String;)Ljava/util/regex/Pattern;
                move-result-object v1
                invoke-virtual {v1, v0}, Ljava/util/regex/Pattern;->matcher(Ljava/lang/CharSequence;)Ljava/util/regex/Matcher;
                move-result-object v1
                invoke-virtual {v1}, Ljava/util/regex/Matcher;->find()Z
                move-result v2
                if-nez v2, :cond_3b

                :cond_26
                invoke-virtual {p0}, Lcom/facebook/react/modules/share/ShareModule;->getReactApplicationContext()Lcom/facebook/react/bridge/ReactApplicationContext;
                move-result-object v0
                invoke-virtual {v0}, Lcom/facebook/react/bridge/ReactApplicationContext;->getCurrentActivity()Landroid/app/Activity;
                move-result-object v0
                if-eqz v0, :cond_51

                new-instance v1, Lcom/tiemtruyen/helper/OfflineDownloader${'$'}DownloadTask${'$'}1;
                const-string v2, "Không tìm thấy Slug! Hãy Share từ màn hình Chi tiết truyện."
                invoke-direct {v1, v0, v2}, Lcom/tiemtruyen/helper/OfflineDownloader${'$'}DownloadTask${'$'}1;-><init>(Landroid/content/Context;Ljava/lang/String;)V
                invoke-virtual {v0, v1}, Landroid/app/Activity;->runOnUiThread(Ljava/lang/Runnable;)V
                return-void

                :cond_3b
                invoke-virtual {v1}, Ljava/util/regex/Matcher;->group()Ljava/lang/String;
                move-result-object v3
                invoke-virtual {p0}, Lcom/facebook/react/modules/share/ShareModule;->getReactApplicationContext()Lcom/facebook/react/bridge/ReactApplicationContext;
                move-result-object v0
                invoke-virtual {v0}, Lcom/facebook/react/bridge/ReactApplicationContext;->getCurrentActivity()Landroid/app/Activity;
                move-result-object v0
                if-eqz v0, :cond_51

                new-instance v4, Lcom/tiemtruyen/helper/OfflineDownloader${'$'}DialogRunnable;
                invoke-direct {v4, v0, v3}, Lcom/tiemtruyen/helper/OfflineDownloader${'$'}DialogRunnable;-><init>(Landroid/app/Activity;Ljava/lang/String;)V
                invoke-virtual {v0, v4}, Landroid/app/Activity;->runOnUiThread(Ljava/lang/Runnable;)V

                :cond_51
                return-void
            """.trimIndent()
        )
    }
}
