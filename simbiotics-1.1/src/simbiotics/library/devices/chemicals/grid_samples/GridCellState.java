package simbiotics.library.devices.chemicals.grid_samples;

import cx3dp.physics.diffusion.AbstractDiffusionNode;
import cx3dp.physics.diffusion.DiffusionNodeManager;
import simbiotics.utils.orientation.Axis;
import simbiotics.plugs.base.Exporter;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iState;
import simbiotics.core.model.World;
import simbiotics.library.devices.chemicals.GridSampler;
import simbiotics.utils.tools.model_encoding.Encoding;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 02/09/17.
 */
public class GridCellState implements iGridSample<HashMap<String, double[][][]>> {
    public String chemical_id;

    public GridCellState(){
    }

    public GridCellState(String chemical_id){
        this.chemical_id = chemical_id;
    }

    public GridCellState getCopy(){
        return new GridCellState(chemical_id);
    }

    public String getName(){
        return "total_cell_state";
    }

    public double[][][] last_sample;

    /**
     * Take a grid sample
     **/
    public HashMap<String, double[][][]> takeSample(Encoding encoding){

        ArrayList<String> chemical_species = null;
        if(this.chemical_id != null){
            chemical_species = new ArrayList();
            chemical_species.add(this.chemical_id);
        }else{
            chemical_species = World.getInstance().getChemicalSpecies();
        }
        GridSampler criteria = encoding.getData("exporter");

        HashMap<String, double[][][]> total_image = new HashMap<>();
        double margin = 0.01;

        for(int chemical_index = 0; chemical_index < chemical_species.size(); chemical_index++){
            String chemical_id = chemical_species.get(chemical_index);

            int x_indices = criteria.planeLock(Axis.X) ? 1 : (int) (criteria.getLimit()[0] / criteria.resolution[0]) * 2;
            int y_indices = criteria.planeLock(Axis.Y) ? 1 : (int) (criteria.getLimit()[1] / criteria.resolution[1]) * 2;
            int z_indices = criteria.planeLock(Axis.Z) ? 1 : (int) (criteria.getLimit()[2] / criteria.resolution[2]) * 2;
            x_indices = x_indices <= 0 ? 1 : x_indices;
            y_indices = y_indices <= 0 ? 1 : y_indices;
            z_indices = z_indices <= 0 ? 1 : z_indices;

            int[] order = new int[3];
            if(criteria.frame_axis == Axis.Z){
                order[0] = z_indices;
                order[1] = x_indices;
                order[2] = y_indices;
            }
            if(criteria.frame_axis == Axis.Y){
                order[0] = y_indices;
                order[1] = x_indices;
                order[2] = z_indices;
            }
            if(criteria.frame_axis == Axis.X){
                order[0] = x_indices;
                order[1] = y_indices;
                order[2] = z_indices;
            }
            double[][][] field_image = new double[order[0]][order[1]][order[2]];

            for(int i = 0; i < x_indices; i++){
                for(int j = 0; j < y_indices; j++){
                    for(int k = 0; k < z_indices; k++){
                        double[] position = new double[criteria.axes.length];
                        position[0] = criteria.planeLock(criteria.axes[0]) ? criteria.getPlane(criteria.axes[0]) : (i * criteria.resolution[0]) - criteria.getLimit()[0] + margin;
                        position[1] = criteria.planeLock(criteria.axes[1]) ? criteria.getPlane(criteria.axes[1]) : (j * criteria.resolution[1]) - criteria.getLimit()[1] + margin;
                        position[2] = criteria.planeLock(criteria.axes[2]) ? criteria.getPlane(criteria.axes[2]) : (k * criteria.resolution[2]) - criteria.getLimit()[2] + margin;

                        ArrayList<iAgent> cells = null;
                        ArrayList<AbstractDiffusionNode> diffusion_nodes = DiffusionNodeManager.getInstance().getAllDiffusionLeaves();

                        for(AbstractDiffusionNode diffusion_node : diffusion_nodes)
                            if(diffusion_node.contains(position))
                                cells = diffusion_node.getCells();

                        double total = 0;
                        int n = 0;
                        if(cells == null)
                            continue;

                        for(iAgent cell : cells){
                            iState state = cell.getState(this.chemical_id);
                            if(state == null)
                                continue;

                            total += (double) state.getValue();
                            n++;
                        }

                        double result = total;
                        result = Double.isNaN(result) ? 0.0 : result;

                        int[] index = new int[3];
                        if(criteria.frame_axis == Axis.Z){
                            index[0] = k;
                            index[1] = i;
                            index[2] = j;
                        }
                        if(criteria.frame_axis == Axis.Y){
                            index[0] = j;
                            index[1] = i;
                            index[2] = k;
                        }
                        if(criteria.frame_axis == Axis.X){
                            index[0] = i;
                            index[1] = j;
                            index[2] = k;
                        }

                        field_image[index[0]][index[1]][index[2]] = result;
                    }
                }
            }
            last_sample = field_image;
            total_image.put(chemical_species.get(chemical_index), field_image);
        }
        return total_image;
    }

    public void encodeImage(Encoding encoding){
        GridSampler grid_exporter = encoding.getData("exporter");

        HashMap<String, double[][][]> total_image = takeSample(encoding);

        for(Map.Entry<String, double[][][]> chemical_image : total_image.entrySet()){
            String chemical_id = chemical_image.getKey();
            Exporter exporter = new Exporter(grid_exporter.getOriginalFilepath(), (grid_exporter.include_exporter_name ? grid_exporter.exporter_id + "_" : "") + getName() + "_" + chemical_id + "_" + World.getInstance().getWorldTime());
            exporter.init(grid_exporter.getModel());

            double[][][] image = chemical_image.getValue();

            boolean newline = true;
            boolean other_newline = true;

            if(image[0].length == 1)
                newline = false;


            if(image[0][0].length == 1)
                other_newline = false;

            for(int i = 0; i < image.length; i++){
                double[][] slice = image[i];
                for(int j = 0; j < slice.length; j++){
                    double[] segment = slice[j];
                    for(int k = 0; k < segment.length; k++){
                        exporter.print(String.valueOf(segment[k]));
                    }
                    if(other_newline)
                        exporter.println();
                }
                if(newline)
                    exporter.println();
            }
            exporter.finish(true, false);

        }
    }
}
