package simbiotics.library.devices.chemicals.grid_samples;

import cx3dp.physics.diffusion.AbstractDiffusionNode;
import cx3dp.physics.diffusion.DiffusionNodeManager;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iState;
import simbiotics.utils.tools.model_encoding.Encoding;

import java.util.ArrayList;

/**
 * Created by jonny on 02/09/17.
 */
public class GridTotalCellStateOld implements iGridSampleOld<Double> {
    public String chemical_id;

    public GridTotalCellStateOld(){}
    public GridTotalCellStateOld(String chemical_id){
        this.chemical_id = chemical_id;
    }
    public GridTotalCellStateOld getCopy(){
        return new GridTotalCellStateOld(chemical_id);
    }

    @Override
    public String getName(){
        return "total_cell_state";
    }

    @Override
    public Double takeSample(Encoding criteria){
        double[] position = criteria.getData("position");

        ArrayList<iAgent> cells = null;
        ArrayList<AbstractDiffusionNode> diffusion_nodes = DiffusionNodeManager.getInstance().getAllDiffusionLeaves();

        for(AbstractDiffusionNode diffusion_node : diffusion_nodes)
            if(diffusion_node.contains(position))
                cells = diffusion_node.getCells();

        double total = 0;
        int n = 0;
        if(cells == null)
            return 0.0;

        for(iAgent cell : cells){
            iState state = cell.getState(chemical_id);
            if(state == null)
                continue;
            total += (double)state.getValue();
            n++;
        }
        return total / n;
    }
}
