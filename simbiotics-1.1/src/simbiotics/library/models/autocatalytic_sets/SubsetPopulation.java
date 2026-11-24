package simbiotics.library.models.autocatalytic_sets;

import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;
import simbiotics.plugs.base.Sample;
import simbiotics.library.models.autocatalytic_sets.RAFs.RAFReporter;

/**
 * Created by jonny on 15/06/17.
 */
public class SubsetPopulation extends Sample {
    String subset_state;

    public SubsetPopulation(String subset_state){
        this.subset_state = subset_state;
    }

    @Override
    public double takeSample(){
        int counter = 0;
        for(iAgent cell : World.getInstance().getCellList()){
            RAFReporter reporter = cell.getCellModuleCasted("reporter");
            if(subset_state.equals(reporter.state))
                counter++;
        }
        return counter;
    }

    @Override
    public String getID(){
        return subset_state;
    }
}
