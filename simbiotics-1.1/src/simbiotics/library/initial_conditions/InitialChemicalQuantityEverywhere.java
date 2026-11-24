package simbiotics.library.initial_conditions;

import simbiotics.plugs.interfaces.iInitialCondition;
import simbiotics.core.model.World;

/**
 * Created by jonny on 09/11/17.
 */
public class InitialChemicalQuantityEverywhere extends InitialCondition {

    public String chemical_id = "";
    public double quantity = 0;

    public InitialChemicalQuantityEverywhere(){
        super("initial_chemical_quantity_everywhere");
    }
    public InitialChemicalQuantityEverywhere(String chemical_id, double quantity){
        this();
        this.chemical_id = chemical_id;
        this.quantity = quantity;
    }

    @Override
    public void run(World world){
        world.setExtracellularQuantityEverywhere(chemical_id, quantity);
    }

    @Override
    public iInitialCondition getCopy(){
        InitialChemicalQuantityEverywhere initial = new InitialChemicalQuantityEverywhere(chemical_id, quantity);
        initial.initial_condition_id = initial_condition_id;
        initial.initial_condition_key = initial_condition_key;
        return initial;
    }
}
