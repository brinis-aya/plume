package plume;

import java.util.List;
import java.util.stream.Collectors;

/** Plusieurs erreurs trouvées en une seule passe (le parser et le vérificateur continuent après une erreur). */
public final class CompileErrors extends LangError {

    private final List<LangError> errors;

    private CompileErrors(List<LangError> errors) {
        super(errors.get(0).detail(), errors.get(0).line(), errors.get(0).col());
        this.errors = List.copyOf(errors);
    }

    /** Ne lève rien si la liste est vide, l'erreur seule s'il n'y en a qu'une, sinon le lot. */
    public static void throwIfAny(List<LangError> errors) {
        if (errors.size() == 1) throw errors.get(0);
        if (!errors.isEmpty()) throw new CompileErrors(errors);
    }

    public List<LangError> errors() { return errors; }

    @Override
    public String getMessage() {
        return errors.stream().map(LangError::getMessage).collect(Collectors.joining("\n"));
    }

    /** Chaque erreur avec son propre extrait du source. */
    @Override
    public String render(String source) {
        return errors.stream().map(e -> e.render(source)).collect(Collectors.joining("\n"));
    }
}
