package simbiotics.library.initial_conditions;

import simbiotics.library.chemistry.Chemical;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iInitialCondition;
import simbiotics.core.model.World;

/**
 * Created by jonny on 09/11/17.
 */
public class InitialIntracellularChemicalQuantity extends InitialCondition {

    public String species_id = "";
    public String chemical_id = "";
    public double quantity = 0;

    public InitialIntracellularChemicalQuantity(){
        super("initial_intracellular_chemical_quantity");
    }
    public InitialIntracellularChemicalQuantity(String species_id, String chemical_id, double quantity){
        this();
        this.species_id = species_id;
        this.chemical_id = chemical_id;
        this.quantity = quantity;
    }

    @Override
    public void run(World world){
        for(iAgent cell : World.getInstance().getCellList()){
            if(cell.getAgentType().equals(species_id)){
                if(!cell.getBody().getIntracellularChemicals().containsKey(chemical_id)){
                    if(!World.getInstance().getChemicalMap().containsKey(chemical_id)){
                        cell.getBody().addIntracellularChemical(new Chemical(chemical_id));
                    }else{
                        cell.getBody().addIntracellularChemical(World.getInstance().getChemicalMap().get(chemical_id).getCopy());
                    }
                }
                Chemical chemical = cell.getBody().getIntracellularChemicals().get(chemical_id);
                chemical.setQuantity(quantity);
                chemical.applyCalculations();
            }
        }
    }

    @Override
    public iInitialCondition getCopy(){
        InitialIntracellularChemicalQuantity initial = new InitialIntracellularChemicalQuantity(species_id, chemical_id, quantity);
        initial.initial_condition_id = initial_condition_id;
        initial.initial_condition_key = initial_condition_key;
        initial.on = on;
        return initial;
    }
}
