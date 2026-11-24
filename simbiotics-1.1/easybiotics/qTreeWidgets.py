from kivy.app import App
from kivy.base import runTouchApp
from kivy.lang import Builder
from kivy.properties import ListProperty
from kivy.uix.boxlayout import BoxLayout
from kivy.properties import ObjectProperty, StringProperty
from kivy.core.window import Window
from kivy.uix.popup import Popup
from kivy.uix.textinput import TextInput
from kivy.uix.screenmanager import ScreenManager, Screen, FadeTransition
from kivy.base import EventLoop 
from kivy.uix.scrollview import ScrollView
from kivy.uix.gridlayout import GridLayout
from kivy.uix.widget import Widget
from kivy.uix.treeview import TreeView, TreeViewNode
from kivy.uix.treeview import TreeViewLabel
from kivy.uix.button import Button
from kivy.uix.floatlayout import FloatLayout
from kivy.uix.bubble import Bubble
from kivy.uix.label import Label
from kivy.config import Config
from kivy.uix.listview import ListItemButton
from kivy.uix.filechooser import FileChooserListView
from kivy.uix.dropdown import DropDown
from kivy.uix.actionbar import ActionButton
from kivy.graphics import Color, Rectangle
from kivy.uix.spinner import Spinner
from kivy.uix.switch import Switch
from kivy.adapters.simplelistadapter import SimpleListAdapter
from kivy.uix.listview import ListView
from kivy.adapters.listadapter import ListAdapter
from kivy.properties import ObjectProperty
from kivy.uix.listview import ListItemButton
 
from qWidgets import *

from qSimulator import Simbiotics

global simbiotics
simbiotics = Simbiotics()

################----------------------------------------------------------------!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!
#		    Tree Widgets
################----------------------------------------------------------------!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!

class TreeWidget(FloatLayout):
    pass

class CustomTreeView(TreeView):
    def select_node(self, node):
        if node.no_selection:
            return
        if self._selected_node:
            self._selected_node.is_selected = False
        node.is_selected = True
        self._selected_node = node

# Tree view button

class SearchViewButton(ListItemButton):
	pass
	# def on_touch_down(self, touch):
	#	 super(ListItemButton, self).on_touch_down(touch)
		 #qUtility.getModelEditorScreen().search_manager.selectSearchItem()
		 
		 
class TreeViewButton(Button, TreeViewLabel):
    def __init__(self, user=None, path=None, **kwargs):
        super(TreeViewButton, self).__init__(**kwargs)
        self.user = user
        self.path = path
        self.value = None

    def on_release(self):
        pass#print "TreeViewbutton.on_release()"

    def on_touch_down(self, touch):
        print touch
        print "TreeViewButton.on_touch_down() - Touched user["+str(self.user)+"], path["+str(self.path)+"], value["+str(self.value)+"], text["+str(self.text)+"]"
        #print "\t touch is double tap?: " + str(touch.is_double_tap)
        global mouse
        
        if touch:
			mouse = touch.button
        app = App.get_running_app()
        screen = app.root.get_screen("model_edit")
        is_config_object = False
        
        screen.selected = self
        if len(self.path.split("/")) > 1:
			if self.path.split("/")[-2] == "samples" or self.path.split("/")[-2] == "saved" or self.path.split("/")[-2] == "kinetic_factors":
				pass
			else:
				screen.target_node = screen.model_file+"/"+("/".join(self.path.split("/")[:-1]))
        
        if screen.config_file in self.path:
			is_config_object = True
			
        if touch:
            if mouse == 'left':
				screen.remove_bubble(touch)
            elif mouse == 'right':
				self.show_bubble(touch, is_config_object, self.text)

        populated = False
        if screen.current_popup:
            if hasattr(screen.current_popup, 'the_text'):
                if screen.current_popup.the_text :
                    to_display = str(self.value)
                    if not to_display or to_display == "None":
                        to_display = str(self.text)
                    
                    screen.current_popup.the_text.font_size = app.fontsize("heading_font_size")
                    screen.current_popup.the_text.color = [1, 0.8, 0.8, 0.8]
                    screen.current_popup.the_text.text = to_display.title().replace("_", " ")
                    
                    if hasattr(screen.current_popup, "the_info_button"):
						screen.current_popup.the_info_button.opacity = 1
						if self.text in screen.valid_modules:
							screen.current_popup.the_info_button.opacity = 0
                    if hasattr(screen.current_popup, "the_display_label"):
						screen.current_popup.the_display_label.opacity = 1
						if self.text in screen.valid_modules:
							screen.current_popup.the_display_label.opacity = 0
						screen.current_popup.the_display_label.font_size = app.fontsize("subheading_font_size")
						screen.current_popup.the_display_label.color = [1, 0.8, 0.8, 0.8]
						screen.current_popup.the_display_label.text = "Parameters"
                    if hasattr(screen.current_popup, "the_description"):
						screen.current_popup.the_description.font_size = app.fontsize("label_font_size")
						screen.current_popup.the_description.color = [0.9, 0.9, 0.9, 0.8]
						description = screen.description_manager.getDescription(to_display)
						if description:
							screen.current_popup.the_description.text = description
					
                    if self.text in screen.valid_modules:
						if hasattr(screen.current_popup, "property_grid"):
							screen.current_popup.property_grid.clear_widgets()
						return

                    screen.display_manager.populateNewModuleWindow(self, screen.current_popup, self.text)
                    populated = True

        if not populated:
			screen.display_manager.updatePropertyWindow()
        if not hasattr(screen.current_popup, 'tree'):
            return      

        if not touch:
			return
			
        if touch.is_double_tap:
            module_id = self.text
            module_id = module_id.replace(": "+str(self.value), "")
            info = {}
            info["the_name"] = screen.current_popup.tree.selected_node.text
            if screen.attachment_info:
                info["the_property"] = screen.attachment_info.get("the_property")
                info["the_property_path"] = screen.attachment_info.get("the_property_path")
                info["selected"] = screen.attachment_info.get("selected")
                info["focussed_text_input"] = screen.attachment_info.get("focussed_text_input")
                info["spinner"] = screen.attachment_info.get("spinner")
            screen.addModuleTo(module_id, self.path, 0, None, info)

    def remove_bubble(self, touch): 
        app = App.get_running_app()
        screen = app.root.get_screen("model_edit")
        if hasattr(screen, 'bubb'):
            screen.remove_widget(screen.bubb)

    def show_bubble(self, touch, is_config_object=False, module_id=None):
        app = App.get_running_app()
        screen = app.root.get_screen("model_edit")
        self.remove_bubble(touch)
        screen.selected = screen.model_edit_tree_obj.selected_node
        
        # IF THEY CLICKED ON THE CONFIG FILE
        if module_id == screen.config_file:
			screen.selected = screen.config_edit_tree_obj.selected_node
			touch.apply_transform_2d(self.to_window)
			screen.bubb = bubb = add_module_plus_only(arrow_pos='left_mid', pos=(touch.x+10, touch.y-60))
			screen.add_widget(bubb)
			return
		
		# IF THEY CLICKED ON A CONFIG OBJECT	 
        if is_config_object:
			return
            
        # EXIT IF THEY'VE CLICK ON THE MAIN 'MODEL' ROOT NODE OR THE MODEL FILE
        if screen.selected.text == "Model" or screen.selected.text == screen.model_file:
			return
		
		# EXIT IF THEY'VE CLICK ON A PERMANENT NODE 
        if not screen.selected.parent_node:
			return
		
		
        if screen.selected.text == "conditions" or screen.selected.text == "actions":
			if "behaviours" in screen.selected.path:
				return False
		
        the_text = screen.selected.text
        path = screen.selected.path	
        stop = False		
        if not screen.isModelConfigOrARootModule(the_text, path):
			if the_text not in screen.structures.keys():
				if the_text not in screen.valid_modules:
					if not the_text == screen.model_file:
						 stop = True
			
			if len(path.split("/")) > 2:
				if path.split("/")[-2] in screen.valid_modules:			
					touch.apply_transform_2d(self.to_window)
					screen.bubb = bubb = add_module_minus_only(arrow_pos='left_mid', pos=(touch.x+10, touch.y-60))
					if hasattr(screen.bubb, "paste"):
						screen.bubb.paste.color = self.getPasteBubbleColour()
					screen.add_widget(screen.bubb)	
					return
        if stop:
			return
						
		# IF THEY CLICKED ON ONE OF THE MAIN MODEL NODES (world, behaviours, morphologies etc...)	
        if screen.selected.parent_node.text == screen.model_file:
            touch.apply_transform_2d(self.to_window)
            screen.bubb = bubb = add_module_plus_only(arrow_pos='left_mid', pos=(touch.x+10, touch.y-60))
            if hasattr(screen.bubb, "paste"):
				screen.bubb.paste.color = self.getPasteBubbleColour()
            screen.add_widget(bubb)
            return
		
		# EXIT IF THEY'VE CLICK ON A CONSTANT
        if screen.selected.parent_node.text == "constants":
            touch.apply_transform_2d(self.to_window)
            screen.bubb = bubb = add_module_minus_only(arrow_pos='left_mid', pos=(touch.x+10, touch.y-60))
            if hasattr(screen.bubb, "paste"):
				screen.bubb.paste.color = self.getPasteBubbleColour()
            screen.add_widget(bubb)
            return
            		
        if not hasattr(screen, 'bubb'):
            touch.apply_transform_2d(self.to_window)
            screen.bubb = bubb = self.resolveBubble(touch)
            if hasattr(screen.bubb, "paste"):
				screen.bubb.paste.color = self.getPasteBubbleColour()
            screen.add_widget(bubb)
        else:
            screen.remove_widget(screen.bubb)

    def getPasteBubbleColour(self):
		if qUtility.getModelEditorScreen().keyboard_manager.copy_buffer:
			return [0.9, 0.9, 1.0, 1.0]
		else:
			return [0.5, 0.5, 0.5, 0.9]
		
    def resolveBubble(self, touch):
        return add_module_plus_only(arrow_pos='left_mid', pos=(touch.x+10, touch.y-60))

class MyTreeViewLabel(Button, TreeViewLabel):
     def __init__(self, user=None, path=None, **kwargs):
        super(TreeViewButton, self).__init__(**kwargs)
        self.user = user
        self.path = path
        self.value = None
        
 
class SelectGraphButton(Button, TreeViewLabel):
    def __init__(self, user=None, selectable=False, path=None, **kwargs):
		super(SelectGraphButton, self).__init__(**kwargs)
		self.user = user
		self.selectable = selectable
		self.path = path
		self.value = None
        
    def on_touch_down(self, touch):
		screen = App.get_running_app().root.get_screen("model_edit")
		if self.selectable:
			screen.graph_manager.selectGraph(self)    

class SelectParameterButton(Button, TreeViewLabel):
    def __init__(self, user=None, selectable=False, path=None, **kwargs):
		super(SelectParameterButton, self).__init__(**kwargs)
		self.user = user
		self.selectable = selectable
		self.path = path
		self.value = None
        
    def on_touch_down(self, touch):
		screen = App.get_running_app().root.get_screen("model_edit")
		if self.selectable:
			screen.parameter_sweeper.selectParameter(self)
		
class LoadExampleButton(Button, TreeViewLabel):
    def __init__(self, user=None, path=None, **kwargs):
        super(LoadExampleButton, self).__init__(**kwargs)
        self.user = user
        self.path = path
        self.value = None

    def on_touch_down(self, touch):
        #print "->LoadExampleButton.on_touch_down() - Touched user["+str(self.user)+"], path["+str(self.path)+"], value["+str(self.value)+"], text["+str(self.text)+"]"
        #print "\ttouch is double tap: " + str(touch.is_double_tap)
        global mouse
        app = App.get_running_app()
        screen = app.root.get_screen("model_edit")
        screen.display_manager.clearPropertyWindow()
        if not hasattr(screen.current_popup, "the_dir"):
			return
        screen.current_popup.the_dir.text = screen.examples_dir

        if "java" in self.text:
            screen = app.root.get_screen("simbiotics")
            the_path = screen.current_popup.tree.selected_node.path + screen.current_popup.tree.selected_node.text
            the_path = the_path.split("src/")[1]
            the_path = the_path.replace("/", ".")
            screen.current_popup.the_text.text = the_path
            if touch.is_double_tap:
                data = []
                the_path = the_path.replace(".java", "")
                data.append(the_path)
                data.append(app.root.get_screen("model_edit").config_file)
                data.append("")
                data.append("")
                simbiotics.runSimbiotics(data)
            return

        if not "json" in self.text:
            if app.root.get_screen("simbiotics").current_popup:
                if hasattr(app.root.get_screen("simbiotics").current_popup, "the_text"):
                    app.root.get_screen("simbiotics").current_popup.the_text.text = self.text
                    return

        app.root.get_screen('simbiotics').closePopup()
        if not isinstance(self.value, basestring):
            return

        example_file = self.text.replace(": " + self.value, "")
        example_file += ".json"

        mouse = touch.button

        if screen.current_popup:
			if hasattr(screen.current_popup, "the_text"):
				screen.current_popup.the_text.text = example_file

        if touch.is_double_tap:
            print "Loading example model: ["+example_file+"]"
            module_id = self.text
            module_id = module_id.replace(": "+str(self.value), "")
            
            screen.closePopup()
            screen.loadExampleModel(example_file)
	
class LoadExampleBenchButton(Button, TreeViewLabel):
    def __init__(self, user=None, path=None, **kwargs):
        super(LoadExampleBenchButton, self).__init__(**kwargs)
        self.user = user
        self.path = path
        self.value = None

    def on_touch_down(self, touch):
        app = App.get_running_app()
        screen = app.root.get_screen("model_edit")
        example_file = self.text
        if not screen.current_popup:
			return
        screen.current_popup.the_text.text = example_file
        screen.current_popup.the_dir.text = screen.example_benches_dir


        if touch.is_double_tap:
            example_file += ".json"
            print "Loading example workbench: ["+example_file+"]"
            screen.closePopup()
            screen.workbench_manager.loadWorkbenchFromFile(example_file, screen.example_benches_dir)
            #screen.workbench_manager.saveWorkbench(example_file, screen.default_workbench_dir, True)
            screen.saveEverythingToUserDir()
            
class LoadWalkthroughButton(Button, TreeViewLabel):
    def __init__(self, user=None, path=None, **kwargs):
        super(LoadWalkthroughButton, self).__init__(**kwargs)
        self.user = user
        self.path = path
        self.value = None

    def on_touch_down(self, touch):
        app = App.get_running_app()
        screen = app.root.get_screen("model_edit")
        
        tokens = self.text.split("_ ")
        walkthrough_id = "walkthrough"+tokens[0].replace(" ","")
		
        if walkthrough_id == "walkthroughwalkthroughs":
			return
			
        if touch.is_double_tap:
			print "Loading walkthrough: ["+walkthrough_id+"]"
			screen.closePopup()
			screen.wizard.runWalkthrough(walkthrough_id)
			screen.ensureScreen()
