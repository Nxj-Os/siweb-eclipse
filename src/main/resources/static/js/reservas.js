(() => {
    const form = document.querySelector(".reserva-form");
    if (!form) return;

    const roomOptions = [...form.querySelectorAll(".room-option")];
    const roomInputs = roomOptions.map((option) => option.querySelector('input[name="habitacionId"]'));
    const modalityInputs = [...form.querySelectorAll('input[name="modalidadId"]')];
    const customToggle = form.querySelector('input[name="duracionPersonalizada"]');
    const customHours = form.querySelector('input[name="horasPersonalizadas"]');
    const customField = document.querySelector("#custom-duration-field");
    const dateInput = form.querySelector('input[name="fechaReserva"]');
    const timeInput = form.querySelector('input[name="horaInicio"]');
    const guestInput = form.querySelector('input[name="cantidadPersonas"]');
    const searchInput = document.querySelector("#buscar-habitacion");
    const summary = document.querySelector("#disponibilidad-resumen");
    const priceOutput = document.querySelector("#tarifa-seleccionada");
    const noResults = document.querySelector("#sin-resultados");
    const includes = document.querySelector("#preview-includes");
    const previewImage = document.querySelector("#preview-image");
    const galleryPrevious = document.querySelector("#preview-image-prev");
    const galleryNext = document.querySelector("#preview-image-next");
    const galleryCounter = document.querySelector("#preview-image-counter");
    const galleryDots = document.querySelector("#preview-image-dots");
    const calendarRoom = document.querySelector("#calendario-habitacion");
    const calendarDate = document.querySelector("#calendario-horario");
    const calendarSummary = document.querySelector("#calendario-horario-estado");
    const tipoId = form.dataset.tipoId;
    const rates = [...document.querySelectorAll("#tarifa-data li")];
    const defaultSuiteImage = form.dataset.suiteImage || "/img/suite-placeholder.svg";
    let roomGalleries = {};
    let activeGallery = [defaultSuiteImage];
    let activeGalleryIndex = 0;
    let availabilityRequest = 0;
    let calendarRequest = 0;

    const selectedRoom = () => roomInputs.find((input) => input.checked);
    const selectedModality = () => modalityInputs.find((input) => input.checked);
    const hasCustomDuration = () => customToggle.checked;
    const customHoursValue = () => Number(customHours.value);

    function renderGalleryImage() {
        const room = selectedRoom();
        const roomNumber = room?.closest(".room-option").dataset.roomNumber;
        previewImage.src = activeGallery[activeGalleryIndex];
        previewImage.alt = room
            ? `Habitación ${roomNumber}, imagen ${activeGalleryIndex + 1} de ${activeGallery.length}`
            : "Vista de la suite";
        galleryCounter.textContent = `${activeGalleryIndex + 1} / ${activeGallery.length}`;
        galleryDots.querySelectorAll("button").forEach((dot, index) => {
            const active = index === activeGalleryIndex;
            dot.classList.toggle("is-active", active);
            dot.setAttribute("aria-current", active ? "true" : "false");
        });
    }

    function updateRoomGallery() {
        const room = selectedRoom();
        const roomNumber = room?.closest(".room-option").dataset.roomNumber;
        const images = room ? roomGalleries[roomNumber] : null;
        activeGallery = Array.isArray(images) && images.length ? images : [defaultSuiteImage];
        activeGalleryIndex = 0;
        galleryDots.replaceChildren();

        const hasCarousel = Boolean(room && activeGallery.length > 1);
        galleryPrevious.hidden = !hasCarousel;
        galleryNext.hidden = !hasCarousel;
        galleryCounter.hidden = !hasCarousel;
        galleryDots.hidden = !hasCarousel;

        if (hasCarousel) {
            activeGallery.forEach((image, index) => {
                const dot = document.createElement("button");
                dot.type = "button";
                dot.className = "room-gallery__dot";
                dot.setAttribute("aria-label", `Ver imagen ${index + 1}`);
                dot.addEventListener("click", () => {
                    activeGalleryIndex = index;
                    renderGalleryImage();
                });
                galleryDots.appendChild(dot);
            });
        }
        renderGalleryImage();
    }

    function moveGallery(step) {
        if (activeGallery.length < 2) return;
        activeGalleryIndex = (activeGalleryIndex + step + activeGallery.length) % activeGallery.length;
        renderGalleryImage();
    }

    function updateRoomCardImages() {
        roomOptions.forEach((option) => {
            const roomNumber = option.dataset.roomNumber;
            const images = roomGalleries[roomNumber];
            const image = option.querySelector(".room-option__image img");
            if (Array.isArray(images) && images.length && image) image.src = images[0];
        });
    }

    async function loadRoomGalleries() {
        try {
            const response = await fetch(form.dataset.galeriaUrl, {
                headers: { Accept: "application/json" },
                credentials: "same-origin",
                cache: "force-cache"
            });
            if (!response.ok) throw new Error(`HTTP ${response.status}`);
            roomGalleries = await response.json();
            updateRoomCardImages();
            updateRoomGallery();
        } catch (error) {
            console.error("Error al cargar las galerías de habitaciones:", error);
        }
    }

    function synchronizeDurationControls() {
        const custom = hasCustomDuration();
        if (custom) modalityInputs.forEach((input) => { input.checked = false; });
        modalityInputs.forEach((input) => { input.required = !custom; });
        customField.hidden = !custom;
        customHours.disabled = !custom;
        customHours.required = custom;
    }

    function updatePreview() {
        const room = selectedRoom();
        const modality = selectedModality();
        const custom = hasCustomDuration();
        const hours = customHoursValue();
        const validCustomHours = custom && Number.isInteger(hours) && hours >= 1 && hours <= 72;
        const durationMinutes = custom
            ? (validCustomHours ? hours * 60 : 0)
            : Number(modality?.dataset.duracionMinutos || 0);

        document.querySelector("#preview-room").textContent =
            room ? `Habitación ${room.closest(".room-option").dataset.roomNumber}` : "Por elegir";
        document.querySelector("#preview-guests").textContent = guestInput.value || "1";
        document.querySelector("#preview-duration").textContent = custom
            ? (validCustomHours ? `${hours} horas personalizadas` : "Elige las horas")
            : (modality ? modality.dataset.nombre : "Por elegir");
        const features = (includes.dataset.incluye || "").split("|").filter(Boolean);
        if (features.length) {
            includes.replaceChildren(...features.map((feature) => {
                const tag = document.createElement("span");
                tag.textContent = feature;
                return tag;
            }));
        }

        if (!dateInput.value || !timeInput.value) {
            document.querySelector("#preview-start").textContent = "Por elegir";
            document.querySelector("#preview-end").textContent = "Por elegir";
            return;
        }

        const start = new Date(`${dateInput.value}T${timeInput.value}`);
        const end = new Date(start.getTime() + durationMinutes * 60000);
        document.querySelector("#preview-start").textContent =
            start.toLocaleString("es-PE", { dateStyle: "medium", timeStyle: "short" });
        document.querySelector("#preview-end").textContent = durationMinutes
            ? end.toLocaleString("es-PE", { dateStyle: "medium", timeStyle: "short" })
            : "Elige una duración";
    }

    function buscarTarifa(modalidadId, fecha) {
        return rates.find((item) => item.dataset.tipo === tipoId
            && item.dataset.modalidad === String(modalidadId)
            && (!item.dataset.desde || item.dataset.desde <= fecha)
            && (!item.dataset.hasta || item.dataset.hasta >= fecha));
    }

    function updatePrice() {
        const custom = hasCustomDuration();
        const modality = selectedModality();
        const hours = customHoursValue();
        if (custom && (!Number.isInteger(hours) || hours < 1 || hours > 72)) {
            priceOutput.textContent = "Elige entre 1 y 72 horas para calcular el precio.";
            return;
        }
        const tariffModality = custom
            ? modalityInputs.find((item) => Number(item.dataset.duracionMinutos) === 240)
            : modality;
        if (!tariffModality) {
            priceOutput.textContent = "Selecciona la duración para consultar el precio.";
            return;
        }
        const rate = buscarTarifa(tariffModality.value, dateInput.value);
        if (!rate) {
            priceOutput.textContent = "No hay una tarifa configurada para esa duración y fecha.";
            return;
        }
        const total = custom
            ? Number(rate.dataset.precio) * hours / 4
            : Number(rate.dataset.precio);
        priceOutput.textContent = `Total de la estadía: S/ ${total.toFixed(2)}`;
    }

    function updateSearch() {
        const query = (searchInput.value || "").trim().toLowerCase();
        let visibleCount = 0;
        roomOptions.forEach((option) => {
            const matches = option.dataset.roomNumber.toLowerCase().includes(query);
            option.hidden = !matches;
            if (matches) visibleCount += 1;
        });
        noResults.hidden = visibleCount > 0;
    }

    async function refreshAvailability() {
        const requestId = ++availabilityRequest;
        const custom = hasCustomDuration();
        const modality = selectedModality();
        const hours = customHoursValue();
        if (!dateInput.value || !timeInput.value || (!custom && !modality)) {
            summary.textContent = "Elige fecha, hora y duración para consultar disponibilidad.";
            return;
        }
        if (custom && (!Number.isInteger(hours) || hours < 1 || hours > 72)) {
            roomInputs.forEach((input) => {
                input.disabled = true;
                input.checked = false;
            });
            summary.textContent = "Indica entre 1 y 72 horas para consultar disponibilidad.";
            updateRoomGallery();
            updatePreview();
            return;
        }
        if (new Date(`${dateInput.value}T${timeInput.value}`) <= new Date()) {
            roomInputs.forEach((input) => {
                input.disabled = true;
                input.checked = false;
            });
            summary.textContent = "Selecciona una fecha y hora futuras para consultar disponibilidad.";
            updateRoomGallery();
            updatePreview();
            return;
        }
        const params = new URLSearchParams({
            tipoHabitacionId: tipoId,
            fechaReserva: dateInput.value,
            horaInicio: timeInput.value
        });
        if (custom) params.set("horasPersonalizadas", String(hours));
        else params.set("modalidadId", modality.value);
        summary.textContent = "Consultando disponibilidad…";
        try {
            const response = await fetch(`${form.dataset.disponibilidadUrl}?${params}`, {
                headers: { Accept: "application/json" },
                credentials: "same-origin",
                cache: "no-store"
            });
            if (!response.ok) throw new Error(`HTTP ${response.status}`);
            const availableIds = new Set((await response.json()).map(String));
            if (requestId !== availabilityRequest) return;

            const selectedRoomBefore = selectedRoom()?.value;
            let availableCount = 0;
            roomOptions.forEach((option, index) => {
                const input = roomInputs[index];
                const available = availableIds.has(String(input.value));
                if (available) availableCount += 1;
                option.classList.toggle("room-option--unavailable", !available);
                option.querySelector("[data-room-status]").textContent =
                    available ? "Disponible" : "Ocupada";
                input.disabled = !available;
                if (!available && input.checked) input.checked = false;
            });
            summary.textContent = availableCount
                ? `${availableCount} habitación${availableCount === 1 ? "" : "es"} disponible${availableCount === 1 ? "" : "s"} para este horario.`
                : "No hay habitaciones disponibles para este horario.";
            if (selectedRoom()?.value !== selectedRoomBefore) updateRoomGallery();
            updatePreview();
        } catch (error) {
            if (requestId !== availabilityRequest) return;
            roomInputs.forEach((input) => {
                input.disabled = true;
                input.checked = false;
            });
            summary.textContent = "No se pudo consultar la disponibilidad. Revisa tu conexión e inténtalo nuevamente.";
            updateRoomGallery();
            console.error("Error al consultar disponibilidad de habitaciones:", error);
        }
    }

    async function refreshRoomCalendar() {
        const requestId = ++calendarRequest;
        if (!calendarRoom.value || !dateInput.value) {
            calendarSummary.textContent = "Selecciona una fecha y habitación para ver el horario.";
            calendarDate.replaceChildren();
            return;
        }
        const params = new URLSearchParams({
            tipoHabitacionId: tipoId,
            habitacionId: calendarRoom.value,
            fechaReserva: dateInput.value
        });
        calendarSummary.textContent = "Actualizando horario…";
        try {
            const response = await fetch(`${form.dataset.horarioUrl}?${params}`, {
                headers: { Accept: "application/json" },
                credentials: "same-origin",
                cache: "no-store"
            });
            if (!response.ok) throw new Error(`HTTP ${response.status}`);
            const calendario = await response.json();
            if (requestId !== calendarRequest) return;

            const etiquetas = {
                DISPONIBLE: "Libre",
                OCUPADA: "Ocupada",
                LIMPIEZA: "En limpieza",
                AVERIA: "En avería",
                PASADA: "Pasada",
                NO_DISPONIBLE: "No disponible"
            };
            const fragmento = document.createDocumentFragment();
            calendario.horas.forEach((franja) => {
                const celda = document.createElement("div");
                celda.className =
                    `hourly-calendar__slot hourly-calendar__slot--${franja.estado.toLowerCase()}`;
                celda.setAttribute("role", "listitem");
                const hora = document.createElement("span");
                hora.textContent = `${String(franja.hora).padStart(2, "0")}:00`;
                const estadoHora = document.createElement("strong");
                estadoHora.textContent = etiquetas[franja.estado] || "No disponible";
                celda.append(hora, estadoHora);
                fragmento.appendChild(celda);
            });
            calendarDate.replaceChildren(fragmento);
            calendarSummary.textContent =
                `Habitación ${calendario.numero} · ${calendario.fecha} · actualizado ${new Date().toLocaleTimeString("es-PE")}.`;
        } catch (error) {
            if (requestId !== calendarRequest) return;
            calendarDate.replaceChildren();
            calendarSummary.textContent = "No se pudo consultar el horario. Inténtalo nuevamente.";
            console.error("Error al consultar el horario de habitación:", error);
        }
    }

    roomInputs.forEach((input) => input.addEventListener("change", () => {
        calendarRoom.value = input.value;
        updateRoomGallery();
        updatePreview();
        refreshRoomCalendar();
    }));
    galleryPrevious.addEventListener("click", () => moveGallery(-1));
    galleryNext.addEventListener("click", () => moveGallery(1));
    modalityInputs.forEach((input) => input.addEventListener("change", () => {
        customToggle.checked = false;
        synchronizeDurationControls();
        updatePreview();
        updatePrice();
        refreshAvailability();
    }));
    customToggle.addEventListener("change", () => {
        synchronizeDurationControls();
        updatePreview();
        updatePrice();
        refreshAvailability();
    });
    customHours.addEventListener("input", () => {
        updatePreview();
        updatePrice();
        refreshAvailability();
    });
    [dateInput, timeInput].forEach((input) => input.addEventListener("change", () => {
        updatePreview();
        updatePrice();
        refreshAvailability();
        if (input === dateInput) refreshRoomCalendar();
    }));
    guestInput.addEventListener("input", updatePreview);
    searchInput.addEventListener("input", updateSearch);
    calendarRoom.addEventListener("change", refreshRoomCalendar);

    form.addEventListener("submit", (event) => {
        const room = selectedRoom();
        if (!room || room.disabled) {
            event.preventDefault();
            summary.textContent = "Selecciona una habitación disponible para continuar.";
            form.querySelector(".reserva-panel").scrollIntoView({ behavior: "smooth", block: "start" });
        }
    });

    document.querySelectorAll("img[data-fallback]").forEach((image) => {
        image.addEventListener("error", () => {
            if (image.src !== new URL(image.dataset.fallback, window.location.origin).href) {
                image.src = image.dataset.fallback;
            }
        }, { once: true });
    });

    synchronizeDurationControls();
    updateSearch();
    updateRoomGallery();
    loadRoomGalleries();
    updatePreview();
    updatePrice();
    refreshAvailability();
    refreshRoomCalendar();
    window.setInterval(() => {
        if (!document.hidden) {
            refreshAvailability();
            refreshRoomCalendar();
        }
    }, 30000);
})();
