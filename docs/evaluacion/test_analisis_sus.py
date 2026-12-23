"""Pruebas del cálculo SUS:  python -m unittest test_analisis_sus.py"""
import unittest

from analisis_sus import adjetivo, intervalo95, puntuacion


class PruebasSus(unittest.TestCase):

    def test_extremos(self):
        self.assertEqual(puntuacion([5, 1] * 5), 100.0)
        self.assertEqual(puntuacion([1, 5] * 5), 0.0)
        self.assertEqual(puntuacion([3] * 10), 50.0)

    def test_ejemplo_a_mano(self):
        # impares: 3+3+3+4+3 = 16; pares: 3+4+3+3+3 = 16; 32 × 2,5 = 80
        self.assertEqual(puntuacion([4, 2, 4, 1, 4, 2, 5, 2, 4, 2]), 80.0)

    def test_respuestas_no_validas(self):
        with self.assertRaises(ValueError):
            puntuacion([3] * 9)
        with self.assertRaises(ValueError):
            puntuacion([0] + [3] * 9)

    def test_intervalo_con_t_de_student(self):
        media, sd, margen = intervalo95([70.0, 80.0])
        self.assertAlmostEqual(media, 75.0)
        self.assertAlmostEqual(sd, 7.0711, places=3)
        self.assertAlmostEqual(margen, 12.706 * 7.0711 / 2 ** 0.5, places=2)
        self.assertEqual(intervalo95([50.0])[1:], (None, None))

    def test_adjetivo_mas_cercano(self):
        self.assertEqual(adjetivo(72), "buena")
        self.assertEqual(adjetivo(86), "excelente")
        self.assertEqual(adjetivo(50), "aceptable (OK)")


if __name__ == "__main__":
    unittest.main()
