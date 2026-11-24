package simbiotics.plugs.base;

import simbiotics.plugs.interfaces.iSpeciesTemplate;
import simbiotics.library.structures.Colour;

/**
 * Created by jonny on 09/11/17.
 */
public class EPSTemplate implements iSpeciesTemplate {
    public double adherence = 0;
    public boolean forms_bonds = false;
    public Colour colour = new Colour();

    public EPSTemplate(){}

    public EPSTemplate getCopy(){
        EPSTemplate template = new EPSTemplate();
        template.adherence = adherence;
        template.forms_bonds = forms_bonds;
        template.colour = colour;
        return template;
    }
}
