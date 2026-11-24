package simbiotics.library.initial_conditions;

import simbiotics.plugs.interfaces.iInitialCondition;
import simbiotics.core.model.World;

/**
 * Created by jonny on 09/11/17.
 */
public class InitialChemicalConcentrationEverywhere extends InitialCondition {

    public String chemical_id = "";
    public double concentration = 0;

    public InitialChemicalConcentrationEverywhere(){
        super("initial_chemical_concentration_everywhere");
    }
    public InitialChemicalConcentrationEverywhere(String chemical_id, double concentration){
        this();
        this.chemical_id = chemical_id;
        this.concentration = concentration;
    }

    @Override
    public void run(World world){
        world.setExtracellularConcentrationEverywhere(chemical_id, concentration);
    }

    @Override
    public iInitialCondition getCopy(){
        InitialChemicalConcentrationEverywhere initial = new InitialChemicalConcentrationEverywhere(chemical_id, concentration);
        initial.initial_condition_id = initial_condition_id;
        initial.initial_condition_key = initial_condition_key;
        return initial;
    }
}
