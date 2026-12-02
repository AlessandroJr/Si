import os
import qrcode
from PIL import Image, ImageDraw


def generar_tarjeta_qr(codigo_qr, nombre, direccion="", latitud=None, longitud=None):
    """
    Genera automáticamente el código QR en imagen PNG con membrete institucional
    y lo almacena en la carpeta estática del servidor y en las carpetas locales del workspace.
    """
    codigo = str(codigo_qr).strip().upper()
    nombre_str = str(nombre).strip() if nombre else "Punto de Recolección"

    detalles = []
    if direccion and str(direccion).strip():
        detalles.append(str(direccion).strip())
    if latitud is not None and longitud is not None:
        try:
            detalles.append(f"GPS: {float(latitud):.6f}, {float(longitud):.6f}")
        except (ValueError, TypeError):
            pass
    subtexto = " · ".join(detalles) if detalles else "EcoRuta · Campus USAT"

    # Generar matriz QR con ZXing / QRCode H
    qr = qrcode.QRCode(
        version=1,
        error_correction=qrcode.constants.ERROR_CORRECT_H,
        box_size=12,
        border=4,
    )
    qr.add_data(codigo)
    qr.make(fit=True)
    img_qr = qr.make_image(fill_color="#1B5E20", back_color="white").convert("RGB")

    w, h = img_qr.size
    total_h = h + 120
    tarjeta = Image.new("RGB", (w, total_h), "white")
    tarjeta.paste(img_qr, (0, 0))

    draw = ImageDraw.Draw(tarjeta)
    draw.line([(20, h), (w - 20, h)], fill="#CBD5E1", width=2)
    draw.text((w // 2, h + 18), codigo, fill="#1B5E20", anchor="mt")
    draw.text((w // 2, h + 48), nombre_str, fill="#1C2826", anchor="mt")
    draw.text((w // 2, h + 78), subtexto[:50], fill="#455A64", anchor="mt")

    # 1. Carpeta estática servible en el backend (Railway / local)
    base_dir = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    qr_dir_static = os.path.join(base_dir, "static", "qr_codes")
    os.makedirs(qr_dir_static, exist_ok=True)
    ruta_static = os.path.join(qr_dir_static, f"{codigo}.png")
    tarjeta.save(ruta_static)

    # 2. Guardar en las carpetas del proyecto en Visual Studio Code
    carpetas_visual = [
        r"D:\EcoRuta\demo_qr",
        r"D:\EcoRuta\EcoRuta\demo_qr",
        r"D:\EcoRuta\EcoRuta\app\src\main\assets\qr_codes"
    ]
    for carpeta in carpetas_visual:
        try:
            os.makedirs(carpeta, exist_ok=True)
            tarjeta.save(os.path.join(carpeta, f"{codigo}.png"))
        except Exception:
            pass

    return ruta_static
