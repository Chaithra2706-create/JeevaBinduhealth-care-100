package com.example.JeevaBindu

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.gson.Gson

// DATA MODELS
data class DonorProfile(val name: String = "", val bloodGroup: String = "", val town: String = "")
data class BloodRequest(val hospital: String = "", val group: String = "", val town: String = "", val isActive: Boolean = false)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sharedPrefs = getSharedPreferences("JeevaStorage", Context.MODE_PRIVATE)
        val gson = Gson()

        setContent {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                val savedJson = sharedPrefs.getString("user_profile", null)
                var userProfile by remember {
                    mutableStateOf(if (savedJson != null) gson.fromJson(savedJson, DonorProfile::class.java) else null)
                }

                if (userProfile == null) {
                    RegistrationScreen { profile ->
                        sharedPrefs.edit().putString("user_profile", gson.toJson(profile)).commit()
                        userProfile = profile
                    }
                } else {
                    JeevaAppContainer(userProfile!!) {
                        sharedPrefs.edit().clear().commit()
                        userProfile = null
                    }
                }
            }
        }
    }
}

@Composable
fun JeevaAppContainer(profile: DonorProfile, onLogout: () -> Unit) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var cloudAlert by remember { mutableStateOf<BloodRequest?>(null) }
    val dbUrl = "https://jeevabindu-backend-default-rtdb.firebaseio.com/"

    LaunchedEffect(Unit) {
        try {
            val database = com.google.firebase.database.FirebaseDatabase.getInstance(dbUrl)
            val ref = database.getReference("current_alert")
            ref.addValueEventListener(object : com.google.firebase.database.ValueEventListener {
                override fun onDataChange(snapshot: com.google.firebase.database.DataSnapshot) {
                    cloudAlert = snapshot.getValue(BloodRequest::class.java)
                }
                override fun onCancelled(error: com.google.firebase.database.DatabaseError) {}
            })
        } catch (e: Exception) {}
    }

    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 }, icon = { Icon(Icons.Default.Favorite, "Alerts") }, label = { Text("Alerts") })
                NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 }, icon = { Icon(Icons.Default.Search, "Directory") }, label = { Text("Directory") })
                NavigationBarItem(selected = selectedTab == 2, onClick = { selectedTab = 2 }, icon = { Icon(Icons.Default.Add, "Request") }, label = { Text("Request") })
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (selectedTab) {
                0 -> DashboardScreen(profile, cloudAlert, onLogout)
                1 -> DirectoryScreen()
                2 -> HospitalRequestScreen(dbUrl)
            }
        }
    }
}

@Composable
fun RegistrationScreen(onRegister: (DonorProfile) -> Unit) {
    var name by remember { mutableStateOf("") }
    var town by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf("O+") }
    var isVerifying by remember { mutableStateOf(false) }
    val bloodGroups = listOf("A+", "A-", "B+", "B-", "O+", "O-", "AB+", "AB-")

    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        if (!isVerifying) {
            Text("Jeeva-Bindu", style = MaterialTheme.typography.displayLarge, color = Color(0xFFD32F2F), fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = town, onValueChange = { town = it }, label = { Text("Town/Panchayat") }, modifier = Modifier.fillMaxWidth())

            Text("Select Blood Group", Modifier.padding(top = 16.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
                bloodGroups.forEach { group ->
                    FilterChip(
                        selected = selectedGroup == group,
                        onClick = { selectedGroup = group },
                        label = { Text(group) },
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            Button(onClick = { isVerifying = true }, modifier = Modifier.fillMaxWidth().padding(top = 16.dp), colors = ButtonDefaults.buttonColors(containerColor = Color.Red)) { Text("VERIFY PHONE") }
        } else {
            var otp by remember { mutableStateOf("") }
            Text("Verification (1234)", style = MaterialTheme.typography.headlineLarge)
            OutlinedTextField(value = otp, onValueChange = { otp = it }, label = { Text("OTP") }, modifier = Modifier.fillMaxWidth())
            Button(onClick = { onRegister(DonorProfile(name, selectedGroup, town)) }, enabled = otp == "1234", modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) { Text("FINISH") }
        }
    }
}

@Composable
fun DashboardScreen(profile: DonorProfile, request: BloodRequest?, onLogout: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("Hello, ${profile.name} 👋", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("${profile.bloodGroup} Donor • ${profile.town}", color = Color.Gray)
            }
            IconButton(onClick = onLogout) { Icon(Icons.Default.ExitToApp, null) }
        }

        Spacer(Modifier.height(24.dp))

        // Check if blood group matches AND town matches
        if (request != null && request.isActive && request.town.equals(profile.town, true) && request.group == profile.bloodGroup) {
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFFD32F2F))) {
                Column(Modifier.padding(16.dp)) {
                    Text("🚨 MATCHING ALERT FOUND", color = Color.White, fontWeight = FontWeight.ExtraBold)
                    Text("Blood Group ${request.group} needed at ${request.hospital}", color = Color.White)
                    Button(onClick = {}, modifier = Modifier.padding(top = 8.dp), colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Red)) { Text("I'M COMING") }
                }
            }
        } else {
            Text("Monitoring for ${profile.bloodGroup} requests in ${profile.town}...", color = Color.Gray, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(30.dp))
        }

        Spacer(Modifier.height(16.dp))
        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9))) {
            Row(Modifier.padding(16.dp)) {
                Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF388E3C))
                Text(" Status: ELIGIBLE", modifier = Modifier.padding(start = 10.dp), color = Color(0xFF388E3C), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun HospitalRequestScreen(dbUrl: String) {
    val context = LocalContext.current
    var hName by remember { mutableStateOf("Laggere Hospital") }
    var hTown by remember { mutableStateOf("Laggere") }
    var hGroup by remember { mutableStateOf("O-") }
    val bloodGroups = listOf("A+", "A-", "B+", "B-", "O+", "O-", "AB+", "AB-")

    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Text("Request Blood", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Color.Red)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(value = hName, onValueChange = { hName = it }, label = { Text("Hospital Name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = hTown, onValueChange = { hTown = it }, label = { Text("Hospital Town") }, modifier = Modifier.fillMaxWidth())

        Text("Select Group Needed", Modifier.padding(top = 16.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
            bloodGroups.forEach { group ->
                FilterChip(selected = hGroup == group, onClick = { hGroup = group }, label = { Text(group) }, modifier = Modifier.padding(horizontal = 4.dp))
            }
        }

        Button(
            onClick = {
                val database = com.google.firebase.database.FirebaseDatabase.getInstance(dbUrl)
                database.getReference("current_alert").setValue(BloodRequest(hName, hGroup, hTown, true))
                    .addOnSuccessListener { android.widget.Toast.makeText(context, "Alert Broadcasted!", android.widget.Toast.LENGTH_SHORT).show() }
            },
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.Black)
        ) { Text("SEND CLOUD ALERT 🚨") }

        Button(
            onClick = {
                val database = com.google.firebase.database.FirebaseDatabase.getInstance(dbUrl)
                database.getReference("current_alert").removeValue()
            },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.Gray)
        ) { Text("CLEAR ALL") }
    }
}

@Composable
fun DirectoryScreen() {
    Text("Donor Directory", Modifier.padding(24.dp), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
}
