(function () {
    if (window.__ANDROID_WEB_SERIAL_INSTALLED__) return;
    window.__ANDROID_WEB_SERIAL_INSTALLED__ = true;

    const bridge = window.AndroidSerialBridge;
    if (!bridge) return;

    // Skip Service Worker registration inside offline APK WebView so APK upgrades always serve latest local HTML
    if (navigator.serviceWorker) {
        try {
            navigator.serviceWorker.register = function () {
                return Promise.resolve({ scope: location.origin + '/' });
            };
        } catch (_) {}
    }

    // Android USB OTG default RX Buffer Timeout: 10ms (applied once if still on default 5ms or prior 30ms)
    try {
        if (!localStorage.getItem('rs232_apk_rx_timeout_v424')) {
            const existingTimeout = localStorage.getItem('rs232_rxTimeoutSetting');
            if (!existingTimeout || existingTimeout === '5' || existingTimeout === '30') {
                localStorage.setItem('rs232_rxTimeoutSetting', '10');
            }
            localStorage.setItem('rs232_apk_rx_timeout_v424', '1');
        }
    } catch (_) {}

    // Pause Auto Polling & block Trigger sends while app is in background / Home screen
    let isInBackground = false;
    let lastBackgroundAt = 0;

    window.__androidSerialOnBackground = function () {
        isInBackground = true;
        const now = Date.now();
        if (now - lastBackgroundAt < 1000) return;
        lastBackgroundAt = now;

        try {
            if (typeof window.stopPolling === 'function') {
                const btn = document.getElementById('togglePollBtn');
                if (btn && btn.classList.contains('btn-disconnect')) {
                    window.stopPolling();
                }
            }
            if (typeof window.cancelAllTriggerPending === 'function') {
                window.cancelAllTriggerPending();
            }
            if (typeof window.pushLog === 'function') {
                window.pushLog([], 'note', new Date(), 0, '已切到背景，Polling 與延遲送出已停止', '#e0b038');
            }
        } catch (_) {}
    };

    window.__androidSerialOnForeground = function () {
        isInBackground = false;
        lastBackgroundAt = 0;
    };

    document.addEventListener('visibilitychange', function () {
        if (document.hidden) {
            window.__androidSerialOnBackground();
        } else {
            window.__androidSerialOnForeground();
        }
    });

    function wrapTriggerSendFunctions() {
        if (typeof window.scheduleTriggerSend === 'function' && !window.scheduleTriggerSend.__androidBgWrapped) {
            const origSchedule = window.scheduleTriggerSend;
            const wrappedSchedule = function () {
                if (isInBackground) return;
                return origSchedule.apply(this, arguments);
            };
            wrappedSchedule.__androidBgWrapped = true;
            window.scheduleTriggerSend = wrappedSchedule;
        }
        if (typeof window.fireTriggerSend === 'function' && !window.fireTriggerSend.__androidBgWrapped) {
            const origFire = window.fireTriggerSend;
            const wrappedFire = function () {
                if (isInBackground) return;
                return origFire.apply(this, arguments);
            };
            wrappedFire.__androidBgWrapped = true;
            window.fireTriggerSend = wrappedFire;
        }
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', wrapTriggerSendFunctions);
    } else {
        wrapTriggerSendFunctions();
    }

    // Inject original clean APK CSS (hide PC-only float button + minimal narrow tweak, no overlapping overrides)
    function injectMobileEnhancements() {
        const overlay = document.getElementById('noSerialOverlay');
        if (overlay) overlay.style.display = 'none';

        if (!document.getElementById('__android_apk_mobile_css__')) {
            const style = document.createElement('style');
            style.id = '__android_apk_mobile_css__';
            style.textContent = `
                /* Hide PC-only floating / PiP log window button inside Android APK */
                #toggleFloatBtn {
                    display: none !important;
                }
                @media (max-width: 540px) {
                    .input-row {
                        grid-template-columns: 32px 52px minmax(105px, 1fr) 74px 66px !important;
                        gap: 4px !important;
                    }
                    .topbar {
                        padding-left: 8px !important;
                        padding-right: 8px !important;
                    }
                }
            `;
            (document.head || document.documentElement).appendChild(style);
        }
    }

    // ── Auto-convert Fullwidth ASCII & Fullwidth Space to Halfwidth (excludes Note/Remark fields) ──
    const TEXT_INPUT_TYPES = new Set(['', 'text', 'search', 'url', 'tel', 'email', 'password']);
    let imeComposing = false;
    let convertingFullwidth = false;

    function isNoteField(el) {
        const id = (el.id || '').toLowerCase();
        const cls = (typeof el.className === 'string' ? el.className : '').toLowerCase();
        return (
            cls.includes('cmd-note-input') ||
            cls.includes('trig-remark') ||
            cls.includes('trigger-note-text') ||
            id.includes('note') ||
            id.includes('remark')
        );
    }

    function toHalfWidth(str) {
        return str
            .replace(/[\uFF01-\uFF5E]/g, function (ch) {
                return String.fromCharCode(ch.charCodeAt(0) - 0xFEE0);
            })
            .replace(/\u3000/g, ' ');
    }

    function normalizeInputElement(el) {
        if (!el || convertingFullwidth) return;
        const tag = el.tagName;
        if (tag !== 'INPUT' && tag !== 'TEXTAREA') return;
        if (el.readOnly || el.disabled) return;
        if (tag === 'INPUT' && !TEXT_INPUT_TYPES.has((el.type || '').toLowerCase())) return;
        if (isNoteField(el)) return;

        const orig = el.value;
        if (!orig) return;
        const converted = toHalfWidth(orig);
        if (converted === orig) return;

        convertingFullwidth = true;
        try {
            let start = null;
            let end = null;
            try {
                start = el.selectionStart;
                end = el.selectionEnd;
            } catch (_) {}

            el.value = converted;

            if (start !== null && end !== null) {
                try {
                    el.setSelectionRange(start, end);
                } catch (_) {}
            }
            el.dispatchEvent(new Event('input', { bubbles: true }));
        } finally {
            convertingFullwidth = false;
        }
    }

    document.addEventListener('compositionstart', function () {
        imeComposing = true;
    }, true);

    document.addEventListener('compositionend', function (e) {
        imeComposing = false;
        normalizeInputElement(e.target);
    }, true);

    document.addEventListener('input', function (e) {
        if (e.isComposing || imeComposing || convertingFullwidth) return;
        normalizeInputElement(e.target);
    }, true);

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', injectMobileEnhancements);
    } else {
        injectMobileEnhancements();
    }

    // ── Intercept Blob URL downloads (<a download="xxx.csv" href="blob:...">) for Android WebView ──
    const blobRegistry = new Map();
    const origCreateObjectURL = URL.createObjectURL.bind(URL);
    const origRevokeObjectURL = URL.revokeObjectURL.bind(URL);

    URL.createObjectURL = function (obj) {
        const url = origCreateObjectURL(obj);
        if (obj instanceof Blob) {
            blobRegistry.set(url, obj);
        }
        return url;
    };

    URL.revokeObjectURL = function (url) {
        setTimeout(function () {
            blobRegistry.delete(url);
            try { origRevokeObjectURL(url); } catch (_) {}
        }, 10000);
    };

    function blobToBase64(blob) {
        return new Promise(function (resolve, reject) {
            const reader = new FileReader();
            reader.onloadend = function () {
                const res = String(reader.result || '');
                const commaIdx = res.indexOf(',');
                resolve(commaIdx >= 0 ? res.slice(commaIdx + 1) : res);
            };
            reader.onerror = reject;
            reader.readAsDataURL(blob);
        });
    }

    const origAnchorClick = HTMLAnchorElement.prototype.click;
    HTMLAnchorElement.prototype.click = function () {
        const downloadName = this.getAttribute('download') || this.download;
        const href = this.href || '';
        if (downloadName && href.startsWith('blob:')) {
            const blob = blobRegistry.get(href);
            if (blob) {
                blobToBase64(blob).then(function (b64) {
                    bridge.saveDownloadedFile(downloadName, blob.type || 'application/octet-stream', b64);
                }).catch(function (err) {
                    console.error('Android blob download failed:', err);
                });
                return;
            }
        }
        return origAnchorClick.apply(this, arguments);
    };

    // ── Base64 <-> Uint8Array helpers ──
    function base64ToUint8Array(b64) {
        const bin = atob(b64);
        const len = bin.length;
        const bytes = new Uint8Array(len);
        for (let i = 0; i < len; i++) {
            bytes[i] = bin.charCodeAt(i);
        }
        return bytes;
    }

    function uint8ArrayToBase64(u8) {
        const bytes = u8 instanceof Uint8Array ? u8 : new Uint8Array(u8);
        let binary = '';
        const chunkSize = 0x8000;
        for (let i = 0; i < bytes.length; i += chunkSize) {
            const sub = bytes.subarray(i, i + chunkSize);
            binary += String.fromCharCode.apply(null, sub);
        }
        return btoa(binary);
    }

    // ── Promise Request Registry for Native Async Callbacks ──
    let nextReqId = 1;
    const pendingRequests = new Map();

    function makeDomError(name, message) {
        try {
            return new DOMException(message, name);
        } catch (_) {
            const e = new Error(message);
            e.name = name;
            return e;
        }
    }

    window.__androidSerialResolve = function (reqId, payloadJson) {
        const entry = pendingRequests.get(reqId);
        if (!entry) return;
        pendingRequests.delete(reqId);
        let parsed = null;
        if (payloadJson) {
            try { parsed = JSON.parse(payloadJson); } catch (_) { parsed = payloadJson; }
        }
        entry.resolve(parsed);
    };

    window.__androidSerialReject = function (reqId, errName, errMsg) {
        const entry = pendingRequests.get(reqId);
        if (!entry) return;
        pendingRequests.delete(reqId);
        entry.reject(makeDomError(errName || 'NetworkError', errMsg || 'Serial operation failed'));
    };

    // ── Active Port Stream State ──
    let activePort = null;
    let activeReadController = null;

    window.__androidSerialOnRx = function (b64Chunk) {
        if (!activeReadController || !b64Chunk) return;
        try {
            const bytes = base64ToUint8Array(b64Chunk);
            if (bytes.length > 0) {
                activeReadController.enqueue(bytes);
            }
        } catch (err) {
            console.error('RX decode error:', err);
        }
    };

    window.__androidSerialOnHardwareDisconnect = function () {
        const disconnectedPort = activePort;
        if (activeReadController) {
            try { activeReadController.close(); } catch (_) {}
            activeReadController = null;
        }
        if (disconnectedPort) {
            disconnectedPort._markClosed();
            activePort = null;
            const evt = new Event('disconnect');
            evt.port = disconnectedPort;
            serialTarget.dispatchEvent(evt);
        }
    };

    // ── AndroidSerialPort (Web Serial Port implementation) ──
    class AndroidSerialPort extends EventTarget {
        constructor(meta) {
            super();
            this._updateMeta(meta);
            this.readable = null;
            this.writable = null;
            this._isOpen = false;
        }

        _updateMeta(meta) {
            this._deviceName = meta.deviceName || '';
            this._vendorId = meta.vendorId || 0;
            this._productId = meta.productId || 0;
            this._portIndex = meta.portIndex || 0;
            this._driverKey = meta.driverKey || 'auto';
            this._driverLabel = meta.driverLabel || '';
            this._dtr = meta.dtr !== undefined ? !!meta.dtr : true;
            this._rts = meta.rts !== undefined ? !!meta.rts : true;
        }

        getInfo() {
            return {
                usbVendorId: this._vendorId,
                usbProductId: this._productId,
                driverName: this._driverLabel
            };
        }

        async open(options) {
            if (this._isOpen) {
                throw makeDomError('InvalidStateError', 'The port is already open.');
            }
            const opts = options || {};
            const baudRate = parseInt(opts.baudRate, 10) || 115200;
            const dataBits = parseInt(opts.dataBits, 10) || 8;
            const stopBits = parseInt(opts.stopBits, 10) || 1;
            const parity = String(opts.parity || 'none').toLowerCase();

            const reqId = nextReqId++;
            await new Promise((resolve, reject) => {
                pendingRequests.set(reqId, { resolve, reject });
                bridge.openPort(
                    reqId,
                    this._deviceName,
                    this._portIndex,
                    this._driverKey,
                    baudRate,
                    dataBits,
                    stopBits,
                    parity,
                    this._dtr,
                    this._rts
                );
            });

            this._isOpen = true;
            activePort = this;

            this.readable = new ReadableStream({
                start(controller) {
                    activeReadController = controller;
                },
                cancel() {
                    activeReadController = null;
                }
            });

            this.writable = new WritableStream({
                write(chunk) {
                    const b64 = uint8ArrayToBase64(chunk);
                    const err = bridge.writeBase64(b64);
                    if (err && err.length > 0) {
                        throw makeDomError('NetworkError', err);
                    }
                }
            });
        }

        async setSignals(signals) {
            if (!this._isOpen || !signals) return;
            const hasDtr = Object.prototype.hasOwnProperty.call(signals, 'dataTerminalReady');
            const hasRts = Object.prototype.hasOwnProperty.call(signals, 'requestToSend');
            if (hasDtr) this._dtr = !!signals.dataTerminalReady;
            if (hasRts) this._rts = !!signals.requestToSend;
            bridge.setControlLines(hasDtr ? (this._dtr ? 1 : 0) : -1, hasRts ? (this._rts ? 1 : 0) : -1);
        }

        async close() {
            if (activeReadController) {
                try { activeReadController.close(); } catch (_) {}
                activeReadController = null;
            }
            this._markClosed();
            if (activePort === this) {
                activePort = null;
            }
            bridge.closePort();
        }

        _markClosed() {
            this._isOpen = false;
            this.readable = null;
            this.writable = null;
        }
    }

    // Cache port instances by deviceName + portIndex so `event.port === port` identity checks always match
    const portCache = new Map();
    function getOrCreatePort(meta) {
        const key = `${meta.deviceName || ''}:${meta.portIndex || 0}`;
        let p = portCache.get(key);
        if (p) {
            p._updateMeta(meta);
        } else {
            p = new AndroidSerialPort(meta);
            portCache.set(key, p);
        }
        return p;
    }

    class AndroidSerial extends EventTarget {
        async requestPort() {
            const reqId = nextReqId++;
            const meta = await new Promise((resolve, reject) => {
                pendingRequests.set(reqId, { resolve, reject });
                bridge.requestPort(reqId);
            });
            return getOrCreatePort(meta);
        }

        async getPorts() {
            try {
                const raw = bridge.getAuthorizedPortsJson();
                const list = JSON.parse(raw || '[]');
                return list.map(getOrCreatePort);
            } catch (_) {
                return [];
            }
        }
    }

    const serialTarget = new AndroidSerial();
    Object.defineProperty(navigator, 'serial', {
        value: serialTarget,
        configurable: true,
        enumerable: true,
        writable: false
    });
})();
