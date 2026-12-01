document.addEventListener("DOMContentLoaded", () => {
    document.querySelectorAll('form[method="post"], form[method="POST"]').forEach((form) => {
        if (form.dataset.noSubmitGuard !== undefined) {
            return;
        }

        form.addEventListener("submit", (event) => {
            // Ne pas bloquer un formulaire annulé par un confirm() ou une validation navigateur.
            if (event.defaultPrevented) {
                return;
            }

            form.setAttribute("aria-busy", "true");
            form.querySelectorAll('button[type="submit"]').forEach((button) => {
                button.disabled = true;
                button.setAttribute("aria-busy", "true");
            });
        });
    });
});
