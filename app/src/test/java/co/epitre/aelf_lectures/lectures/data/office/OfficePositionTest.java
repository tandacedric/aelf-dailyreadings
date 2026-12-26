package co.epitre.aelf_lectures.lectures.data.office;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

class OfficePositionTest {
    private static LectureVariants reading(String... keys) {
        Lecture[] lectures = new Lecture[keys.length];
        for (int i = 0; i < keys.length; i++) {
            lectures[i] = new Lecture();
            lectures[i].key = keys[i];
        }
        return new LectureVariants(Arrays.asList(lectures));
    }

    @Test
    void alternativeTextsAreOnTheSamePage() {
        OfficeVariant mass = new OfficeVariant();
        mass.lectures = Arrays.asList(reading("messe1_lecture1"), reading("messe1_lecture4", "messe1_lecture5"), reading("messe1_lecture6"));
        Office office = new Office();
        office.variants = Arrays.asList(mass);

        assertEquals(0, office.getLecturePosition("messe1_lecture1"));
        assertEquals(1, office.getLecturePosition("messe1_lecture4"));
        assertEquals(1, office.getLecturePosition("messe1_lecture5"));
        assertEquals(2, office.getLecturePosition("messe1_lecture6"));
        assertEquals(-1, office.getLecturePosition("messe2_lecture1"));
    }
}
