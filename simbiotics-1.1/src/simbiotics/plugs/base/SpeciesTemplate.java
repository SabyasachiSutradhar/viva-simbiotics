package simbiotics.plugs.base;

import simbiotics.plugs.interfaces.iSpeciesTemplate;
import simbiotics.library.structures.Colour;
import simbiotics.utils.annotations.IsStructure;

import java.util.ArrayList;

/**
 * Created by jonny on 09/11/17.
 */
public class SpeciesTemplate implements iSpeciesTemplate {
    public String species_id = "";
    public String morphology_id = "";

    @IsStructure
    public ArrayList<String> the_states = new ArrayList<>();

    @IsStructure
    public ArrayList<String> the_links = new ArrayList<>();

    @IsStructure
    public ArrayList<String> the_behaviours = new ArrayList<>();

    public Colour colour = new Colour();

    public SpeciesTemplate(){}

    public SpeciesTemplate getCopy(){
        SpeciesTemplate template = new SpeciesTemplate();
        template.species_id = species_id;
        template.morphology_id = morphology_id;

        for(String module : the_behaviours)
            template.addBehaviour(module);

        for(String state : the_states)
            template.addState(state);

        for(String link : the_links)
            template.addLink(link);

        return template;
    }

    public void addBehaviour(String module_id){
        if(the_behaviours == null)
            the_behaviours = new ArrayList<>();
        the_behaviours.add(module_id);
    }

    public void addState(String module_id){
        if(the_states == null)
            the_states = new ArrayList<>();
        the_states.add(module_id);
    }

    public void addLink(String module_id){
        if(the_links == null)
            the_links = new ArrayList<>();
        the_links.add(module_id);
    }
}
