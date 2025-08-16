import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.io.Serializable;
import java.util.*;
import java.util.List;

public class TaskManager1 extends JFrame {

    // Models to store pending and completed tasks
    private DefaultListModel<Task> pendingTasksModel = new DefaultListModel<>();
    private DefaultListModel<Task> completedTasksModel = new DefaultListModel<>();

    // GUI lists
    private JList<Task> pendingList = new JList<>(pendingTasksModel);
    private JList<Task> completedList = new JList<>(completedTasksModel);

    private JTextField searchField;
    private JComboBox<String> categorySelector;

    // Preset categories
    private Map<String, String[]> taskCategories = new HashMap<>();
    // The Queue that handles processing flow
    private final TaskQueue processingQueue = new TaskQueue();

    private JLabel queueStatusLabel;

    public TaskManager1() {
        setTitle("Task Manager 1 (Queue-Only)");
        setSize(1000,600);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10,10));

        // define categories
        taskCategories.put("Frontend",new String[]{"Wireframe","Design Layout","HTML","CSS","JavaScript"});
        taskCategories.put("Backend",new String[]{"Setup Server","REST APIs","Authentication","Business Logic"});
        taskCategories.put("Database",new String[]{"Design Schema","Create Tables","Set Relations","Seed Data"});
        taskCategories.put("Testing",new String[]{"Unit Test","Integration Test","Fix Bugs","Deployment"});

        setupLists();         // configure list behaviors & listeners
        setupTopPanel();      // top area: search + add buttons
        setupRightPanel();    // right area: action buttons + queue status
        setupBottomPanel();   // bottom area: categories

        // center panel – show pending / completed side-by-side
        JPanel c = new JPanel(new GridLayout(1,2,10,10));
        c.add(new JScrollPane(pendingList));
        c.add(new JScrollPane(completedList));
        add(c,BorderLayout.CENTER);

        updateFlowStatus();   // display initial queue status
    }

    /** Configures list renderers, double-click editing, delete key */
    private void setupLists(){
        pendingList.setFont(new Font("Segoe UI", Font.PLAIN,13));
        completedList.setFont(new Font("Segoe UI", Font.PLAIN,13));

        pendingList.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        completedList.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);

        // Completed list items prefixed with checkmark
        completedList.setCellRenderer(new DefaultListCellRenderer(){
            @Override
            public Component getListCellRendererComponent(JList<?> list,Object value,int index,boolean isSelected,boolean cellHasFocus){
                JLabel l=(JLabel)super.getListCellRendererComponent(list,value,index,isSelected,cellHasFocus);
                l.setText("✔ "+value.toString());
                if(!isSelected)l.setForeground(new Color(0,128,0));
                return l;
            }
        });

        // Double click on pending -> edit
        pendingList.addMouseListener(new MouseAdapter(){
            public void mouseClicked(MouseEvent e){
                if(e.getClickCount()==2){
                    int i=pendingList.locationToIndex(e.getPoint());
                    if(i!=-1)editTaskDialog(i);
                }
            }
        });
        // DEL key removes
        pendingList.addKeyListener(new KeyAdapter(){
            public void keyPressed(KeyEvent e){
                if(e.getKeyCode()==KeyEvent.VK_DELETE)deleteSelected();
            }
        });
    }

    /** Top panel where we search and add a new task */
    private void setupTopPanel(){
        JPanel p=new JPanel(new BorderLayout(8,8));
        searchField=new JTextField("Search tasks...");
        searchField.setForeground(Color.GRAY);
        searchField.setBorder(new CompoundBorder(new LineBorder(Color.LIGHT_GRAY,1,true),new EmptyBorder(5,10,5,10)));

        // placeholder remove/restore behavior
        searchField.addFocusListener(new FocusAdapter(){
            public void focusGained(FocusEvent e){
                if(searchField.getText().equals("Search tasks...")){searchField.setText("");searchField.setForeground(Color.BLACK);}
            }
            public void focusLost(FocusEvent e){
                if(searchField.getText().isEmpty()){searchField.setText("Search tasks...");searchField.setForeground(Color.GRAY);}
            }
        });
        searchField.addKeyListener(new KeyAdapter(){public void keyReleased(KeyEvent e){filterTasks();}});

        JButton clear=new JButton("X");
        clear.setMargin(new Insets(0,5,0,5));
        clear.addActionListener(e->{searchField.setText("");filterTasks();});

        JPanel searchPanel=new JPanel(new BorderLayout());
        searchPanel.add(searchField,BorderLayout.CENTER);
        searchPanel.add(clear,BorderLayout.EAST);

        JButton add=new JButton("Add Task");
        add.addActionListener(e->addTaskDialog());

        p.add(searchPanel,BorderLayout.CENTER);
        p.add(add,BorderLayout.EAST);
        add(p,BorderLayout.NORTH);
    }

    /** Right-side buttons and queue status display */
    private void setupRightPanel(){
        JPanel btns=new JPanel(new GridLayout(0,1,5,5));

        JButton del=new JButton("Delete");
        JButton complete=new JButton("Complete");
        JButton process=new JButton("Process Next (Queue)");

        del.addActionListener(e->deleteSelected());
        complete.addActionListener(e->completeSelected());
        process.addActionListener(e->processNextFromQueue());

        btns.add(del);
        btns.add(complete);
        btns.add(process);

        queueStatusLabel=new JLabel();

        JPanel stat=new JPanel(new GridLayout(1,1));
        stat.setBorder(new TitledBorder("Queue Status"));
        stat.add(queueStatusLabel);

        JPanel wrap=new JPanel(new BorderLayout());
        wrap.add(btns,BorderLayout.CENTER);
        wrap.add(stat,BorderLayout.SOUTH);
        add(wrap,BorderLayout.EAST);
    }

    /** Bottom panel to add auto-generated category tasks */
    private void setupBottomPanel(){
        categorySelector=new JComboBox<>(taskCategories.keySet().toArray(new String[0]));
        JButton addCat=new JButton("Add Category");
        addCat.addActionListener(e->addCategoryTasks());
        JPanel b=new JPanel(new BorderLayout());
        b.add(categorySelector,BorderLayout.CENTER);
        b.add(addCat,BorderLayout.EAST);
        add(b,BorderLayout.SOUTH);
    }

    /** Dialog form for adding a new task */
    private void addTaskDialog(){
        JDialog d=new JDialog(this,"Add Task",true);
        d.setSize(420,280);
        d.setLocationRelativeTo(this);

        JTextField name=new JTextField();name.setBorder(new TitledBorder("Name"));

        JTextArea desc=new JTextArea(4,20);
        desc.setLineWrap(true);desc.setWrapStyleWord(true);
        JScrollPane sp=new JScrollPane(desc);
        sp.setBorder(new TitledBorder("Description"));

        JComboBox<String> prio=new JComboBox<>(new String[]{"Low","Medium","High"});
        prio.setBorder(new TitledBorder("Priority"));

        JButton ok=new JButton("Add"), cancel=new JButton("Cancel");
        ok.addActionListener(e->{
            String n=name.getText().trim(), ds=desc.getText().trim(), p=(String)prio.getSelectedItem();
            if(n.isEmpty()){JOptionPane.showMessageDialog(d,"Enter name");return;}
            Task t=new Task(n,ds,p);
            pendingTasksModel.addElement(t);
            sortTasksByPriority(pendingTasksModel);
            processingQueue.enqueue(t);
            updateFlowStatus();
            d.dispose();
        });
        cancel.addActionListener(e->d.dispose());

        JPanel c=new JPanel(new BorderLayout(5,5));
        c.add(name,BorderLayout.NORTH);
        c.add(sp,BorderLayout.CENTER);
        c.add(prio,BorderLayout.SOUTH);

        JPanel bot=new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bot.add(cancel);bot.add(ok);

        d.add(c);d.add(bot,BorderLayout.SOUTH);
        d.setVisible(true);
    }

    /** Dialog for editing an existing task record */
    private void editTaskDialog(int idx){
        Task old=pendingTasksModel.get(idx);
        JDialog d=new JDialog(this,"Edit",true);
        d.setSize(420,280);d.setLocationRelativeTo(this);

        JTextField name=new JTextField(old.name);
        name.setBorder(new TitledBorder("Name"));
        JTextArea desc=new JTextArea(old.description,4,20);
        desc.setLineWrap(true);JScrollPane sp=new JScrollPane(desc);
        JComboBox<String> prio=new JComboBox<>(new String[]{"Low","Medium","High"});
        prio.setSelectedItem(old.priority);

        JButton save=new JButton("Save"), cancel=new JButton("Cancel");
        save.addActionListener(e->{
            String n=name.getText().trim(), ds=desc.getText().trim(), p=(String)prio.getSelectedItem();
            if(n.isEmpty()){JOptionPane.showMessageDialog(d,"Enter name");return;}
            Task u=new Task(n,ds,p);
            pendingTasksModel.set(idx,u);
            processingQueue.replaceFirst(old,u);
            sortTasksByPriority(pendingTasksModel);
            updateFlowStatus();
            d.dispose();
        });
        cancel.addActionListener(e->d.dispose());

        JPanel c=new JPanel(new BorderLayout());
        c.add(name,BorderLayout.NORTH);c.add(sp,BorderLayout.CENTER);c.add(prio,BorderLayout.SOUTH);

        JPanel b=new JPanel(new FlowLayout(FlowLayout.RIGHT));
        b.add(cancel);b.add(save);

        d.add(c);d.add(b,BorderLayout.SOUTH);d.setVisible(true);
    }

    /** Delete selected items from pending/completed and update queue */
    private void deleteSelected(){
        for(Task t: new ArrayList<>(pendingList.getSelectedValuesList())){
            pendingTasksModel.removeElement(t); processingQueue.remove(t);
        }
        for(Task t:new ArrayList<>(completedList.getSelectedValuesList())) completedTasksModel.removeElement(t);
        updateFlowStatus();
    }

    /** Move from pending to completed */
    private void completeSelected(){
        for(Task t:new ArrayList<>(pendingList.getSelectedValuesList())){
            pendingTasksModel.removeElement(t); completedTasksModel.addElement(t);
            processingQueue.remove(t);
        }
        sortTasksByPriority(completedTasksModel);updateFlowStatus();
    }

    /** Add template tasks based on category (auto enqueue) */
    private void addCategoryTasks(){
        String cat=(String)categorySelector.getSelectedItem();
        for(String n:taskCategories.get(cat)){
            Task t=new Task(n,"Auto:"+cat,"Medium");
            pendingTasksModel.addElement(t);processingQueue.enqueue(t);
        }
        sortTasksByPriority(pendingTasksModel);updateFlowStatus();
    }

    /** Move the next task in queue automatically to completed */
    private void processNextFromQueue(){
        Task t=processingQueue.dequeue();
        if(t==null){JOptionPane.showMessageDialog(this,"Queue empty");return;}
        pendingTasksModel.removeElement(t); completedTasksModel.addElement(t);
        sortTasksByPriority(completedTasksModel); updateFlowStatus();
    }

    /** Search/filter implementation (only pending list) */
    private void filterTasks(){
        String kw=searchField.getText().toLowerCase();
        if(kw.equals("search tasks...")||kw.isEmpty()){pendingList.setModel(pendingTasksModel);return;}
        DefaultListModel<Task> f=new DefaultListModel<>();
        for(int i=0;i<pendingTasksModel.size();i++){
            Task t=pendingTasksModel.get(i);
            if(t.matches(kw))f.addElement(t);
        }
        pendingList.setModel(f);
    }

    /** Show queue length and next item */
    private void updateFlowStatus(){
        Task q=processingQueue.peek();
        queueStatusLabel.setText("Queue: "+processingQueue.size()+" | Next: "+(q==null?"(none)":q.brief()));
    }

    /** Sorts by High -> Medium -> Low */
    private void sortTasksByPriority(DefaultListModel<Task> m){
        List<Task> arr=Collections.list(m.elements());
        arr.sort(Comparator.comparingInt(t->{
            if(t.priority.equals("High"))return 0;
            if(t.priority.equals("Medium"))return 1;
            return 2;
        }));
        m.clear(); for(Task t:arr)m.addElement(t);
    }

    /** Represents a Task object / structure */
    public static class Task implements Serializable {
        public final String name,description,priority;
        public Task(String n,String d,String p){name=n;description=d==null?"":d;priority=p==null?"Medium":p;}
        public boolean matches(String k){k=k.toLowerCase();return name.toLowerCase().contains(k)||description.toLowerCase().contains(k)||priority.toLowerCase().contains(k);}
        public String brief(){return "["+priority+"] "+name;}
        public String toString(){return "["+priority+"] "+name;}
    }

    /** Queue implementation for process flow */
    public static class TaskQueue{
        private LinkedList<Task> list=new LinkedList<>();
        public void enqueue(Task t){list.addLast(t);}     // add to queue
        public Task dequeue(){return list.isEmpty()?null:list.removeFirst();} // remove from queue
        public Task peek(){return list.isEmpty()?null:list.getFirst();}       // see next in line
        public void remove(Task t){list.remove(t);}       // drop a specific
        public void replaceFirst(Task o,Task n){int i=list.indexOf(o);if(i!=-1)list.set(i,n);} // update task
        public int size(){return list.size();}            // current queue count
    }

    public static void main(String[]args){
        SwingUtilities.invokeLater(()->new TaskManager1().setVisible(true));
    }
}
