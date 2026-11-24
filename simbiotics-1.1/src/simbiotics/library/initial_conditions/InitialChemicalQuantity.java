package simbiotics.library.initial_conditions;

import simbiotics.plugs.interfaces.iInitialCondition;
import simbiotics.core.model.World;

/**
 * Created by jonny on 09/11/17.
 */
public class InitialChemicalQuantity extends InitialCondition {

    public String chemical_id = "";
    public double quantity = 0;
    public double[] position = new double[3];

    public InitialChemicalQuantity(){
        super("initial_chemical_quantity");
    }
    public InitialChemicalQuantity(String chemical_id, double quantity, double[] position){
        this();
        this.chemical_id = chemical_id;
        this.quantity = quantity;
        this.position = position;
    }

    @Override
    public void run(World world){
        world.setExtracellularQuantity(chemical_id, quantity, position);
    }

    @Override
    public iInitialCondition getCopy(){
        InitialChemicalQuantity initial = new InitialChemicalQuantity(chemical_id, quantity, position);
        initial.initial_condition_id = initial_condition_id;
        initial.initial_condition_key = initial_condition_key;
        initial.on = on;
        return initial;
    }
}
