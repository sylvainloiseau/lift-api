package fr.cnrs.lacito.liftapi.model;


/// The components that can have annotations and traits, whether or not they can have fields.
public sealed interface ExtensibleWithoutField
    permits HasField, AbstractExtensibleWithoutField {
}
