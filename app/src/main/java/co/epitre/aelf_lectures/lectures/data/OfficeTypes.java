package co.epitre.aelf_lectures.lectures.data;

import androidx.annotation.NonNull;

/**
 * "What to sync" constants
 */

public enum OfficeTypes {
    MESSE(0, "lectures_messe"),
    LECTURES(1, "lectures_lectures"),
    LAUDES(2, "lectures_laudes"),
    TIERCE(3, "lectures_tierce"),
    SEXTE(4, "lectures_sexte"),
    NONE(5, "lectures_none"),
    VEPRES(6, "lectures_vepres"),
    COMPLIES(7, "lectures_complies");

    private String name = "";
    private int position = 0; // FIXME: remove field

    OfficeTypes(int position, String name) {
        this.position = position;
        this.name = name;
    }

    public String apiName() {
        if (this.position == 0) {
            return "messes";
        }
        return this.urlName();
    }

    public String urlName() {
        return this.name.split("_")[1];
    }

    public String actionBarName() {
        if (this.position == 6) {
            return "Vêpres";
        }

        String name = this.name.split("_")[1];
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    public String prettyName() {
        if (this.position == 0) {
            return "de la Messe";
        }

        String name = this.urlName();

        if (name.charAt(name.length() - 1) == 's') {
            return "de l'office des " + name;
        } else {
            return "de l'office de " + name;
        }
    }

    // FIXME: remove
    public int getPosition() {
        return position;
    }

    @NonNull
    public String toString() {
        return name;
    }

}
