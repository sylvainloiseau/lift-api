package fr.cnrs.lacito.liftapi.model;

/**
 * Interface for LIFT components that can have a reference to an 
 * external files documenting a linguistic material (visual representation of a sense or sound recording of a pronunciation).
 */
public sealed interface HasExternalDocument
    permits LiftMedia, LiftIllustration
{
    /**
     * The {@code href} of the external file.
     *
     * @return the {@code href}
     */
    public String getHref();

    /**
     * The label of the external file.
     *
     * @return the label
     */
    public MultiText getLabel();
}
