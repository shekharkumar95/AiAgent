const chatContainer = document.getElementById('chat-container');
const userInput = document.getElementById('user-input');
const sendBtn = document.getElementById('send-btn');
const welcomeScreen = document.querySelector('.welcome-screen');
const voiceToggle = document.getElementById('voice-toggle');
const voiceIcon = document.getElementById('voice-icon');
const clearChat = document.getElementById('clear-chat');
const sidebarToggle = document.getElementById('sidebar-toggle');
const sidebar = document.getElementById('sidebar');
const newChatBtn = document.getElementById('new-chat-btn');
const chatList = document.getElementById('chat-list');

// Auth Elements
const loginOverlay = document.getElementById('login-overlay');
const appContainer = document.querySelector('.app-container');
const loginMethods = document.getElementById('login-methods');
const otpSection = document.getElementById('otp-section');
const profileDetails = document.getElementById('profile-details');
const googleEmailSection = document.getElementById('google-email-section');
const googlePermissionSection = document.getElementById('google-permission-section');
const googleEmailInput = document.getElementById('google-email');
const googleNextBtn = document.getElementById('google-next');
const googleBackBtn = document.getElementById('google-back');
const googleAllowBtn = document.getElementById('google-allow');
const googleDenyBtn = document.getElementById('google-deny');
const mobileLoginBtn = document.getElementById('mobile-login');
const mobileNumberInput = document.getElementById('mobile-number');
const otpCodeInput = document.getElementById('otp-code');
const verifyOtpBtn = document.getElementById('verify-otp');
const userNameInput = document.getElementById('user-name');
const userGroupInput = document.getElementById('user-group');
const userInfoInput = document.getElementById('user-info');
const finishLoginBtn = document.getElementById('finish-login');
const logoutBtn = document.getElementById('logout-btn');
const editProfileBtn = document.getElementById('edit-profile-btn');
const cancelProfileBtn = document.getElementById('cancel-profile-btn');
const profileTitle = document.getElementById('profile-title');
const customGoogleBtn = document.getElementById('google-login');

// Action Elements
const uploadBtn = document.getElementById('upload-btn');
const fileInput = document.getElementById('file-input');
const micBtn = document.getElementById('mic-btn');
const uploadStatus = document.getElementById('upload-status');

let currentUser = JSON.parse(localStorage.getItem('currentUser')) || null;
let currentChatId = localStorage.getItem('currentChatId') || 'chat_' + Date.now();
let isVoiceEnabled = false;
let isRecording = false;
let recognition = null;

// Initialize
window.onload = () => {
    if (currentUser) {
        showApp();
    } else {
        loginOverlay.classList.remove('hidden');
        initGoogleSDK();
    }
    initSpeechRecognition();
};

function initGoogleSDK() {
    if (typeof google !== 'undefined') {
        google.accounts.id.initialize({
            client_id: "YOUR_GOOGLE_CLIENT_ID_HERE.apps.googleusercontent.com",
            callback: (res) => {
                const payload = JSON.parse(atob(res.credential.split('.')[1]));
                checkUserExists(payload.email, 'google', payload.name);
            }
        });
        google.accounts.id.renderButton(
            document.getElementById("google-signin-btn-container"),
            { theme: "outline", size: "large", width: 340 }
        );
    }
}

function initSpeechRecognition() {
    const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (SpeechRecognition) {
        recognition = new SpeechRecognition();
        recognition.continuous = false;
        recognition.lang = 'en-US';
        recognition.interimResults = false;

        recognition.onresult = (event) => {
            const transcript = event.results[0][0].transcript;
            userInput.value = transcript;
            userInput.dispatchEvent(new Event('input'));
            stopRecording();
            handleSend();
        };

        recognition.onend = () => {
            stopRecording();
        };

        recognition.onerror = () => {
            stopRecording();
        };
    } else {
        micBtn.style.display = 'none';
        console.warn("Speech recognition not supported in this browser.");
    }
}

function startRecording() {
    if (recognition && !isRecording) {
        recognition.start();
        isRecording = true;
        micBtn.classList.add('active');
    }
}

function stopRecording() {
    if (recognition && isRecording) {
        recognition.stop();
        isRecording = false;
        micBtn.classList.remove('active');
    }
}

micBtn.onclick = () => {
    if (isRecording) stopRecording();
    else startRecording();
};

// --- Upload Flow ---

uploadBtn.onclick = () => fileInput.click();

fileInput.onchange = async (e) => {
    const file = e.target.files[0];
    if (!file) return;

    uploadStatus.textContent = `Processing ${file.name}...`;
    uploadStatus.classList.remove('hidden');

    const reader = new FileReader();
    reader.onload = async (event) => {
        const content = event.target.result;
        try {
            const res = await fetch('/train-file', {
                method: 'POST',
                body: JSON.stringify({ fileName: file.name, content: content }),
                headers: { 'Content-Type': 'application/json' }
            });
            const data = await res.json();
            
            uploadStatus.textContent = `Success: AI has learned from ${file.name}`;
            addMessage('ai', `I have processed the document **${file.name}**. You can now ask me questions about its content!`);
            
            setTimeout(() => {
                uploadStatus.classList.add('hidden');
            }, 5000);
        } catch (err) {
            uploadStatus.textContent = "Error processing file.";
        }
    };
    reader.readAsText(file);
    fileInput.value = ''; // Reset
};

// --- AUTH FLOW ---

customGoogleBtn.onclick = () => {
    loginMethods.classList.add('hidden');
    googleEmailSection.classList.remove('hidden');
};

googleNextBtn.onclick = () => {
    const email = googleEmailInput.value.trim();
    if (!email) return alert('Enter email');
    googleEmailSection.classList.add('hidden');
    googlePermissionSection.classList.remove('hidden');
};

googleAllowBtn.onclick = () => {
    const email = googleEmailInput.value.trim();
    checkUserExists(email, 'google');
};

googleDenyBtn.onclick = () => {
    googlePermissionSection.classList.add('hidden');
    loginMethods.classList.remove('hidden');
};

googleBackBtn.onclick = () => {
    googleEmailSection.classList.add('hidden');
    loginMethods.classList.remove('hidden');
};

mobileLoginBtn.onclick = () => {
    const phone = mobileNumberInput.value.trim();
    if (!phone) return alert('Enter a mobile number');
    loginMethods.classList.add('hidden');
    otpSection.classList.remove('hidden');
};

verifyOtpBtn.onclick = () => {
    const phone = mobileNumberInput.value.trim();
    const otp = otpCodeInput.value.trim();
    if (otp.length !== 4) return alert('Enter 4-digit OTP');
    checkUserExists(phone, 'mobile');
};

async function checkUserExists(id, type, defaultName = "") {
    try {
        const res = await fetch('/auth/check', {
            method: 'POST',
            body: JSON.stringify({ id }),
            headers: { 'Content-Type': 'application/json' }
        });
        const data = await res.json();

        if (data.status === 'exists') {
            currentUser = data.user;
            finishAuth();
        } else {
            currentUser = { id, type, name: defaultName };
            showProfileSetup(true);
        }
    } catch (e) {
        alert("Server not responding. Re-run the Java Agent.");
    }
}

function showProfileSetup(isNew = true) {
    loginMethods.classList.add('hidden');
    googleEmailSection.classList.add('hidden');
    googlePermissionSection.classList.add('hidden');
    otpSection.classList.add('hidden');
    profileDetails.classList.remove('hidden');
    
    profileTitle.textContent = isNew ? "Create Profile" : "Edit Profile";
    userNameInput.value = currentUser.name || "";
    userGroupInput.value = currentUser.groupId || (currentUser.type === 'google' ? currentUser.id : "");
    userInfoInput.value = currentUser.additionalDetails || "";
    cancelProfileBtn.classList.toggle('hidden', isNew);
    loginOverlay.classList.remove('hidden');
}

editProfileBtn.onclick = () => showProfileSetup(false);
cancelProfileBtn.onclick = () => loginOverlay.classList.add('hidden');

finishLoginBtn.onclick = async () => {
    const name = userNameInput.value.trim();
    const group = userGroupInput.value.trim();
    const details = userInfoInput.value.trim();
    if (!name) return alert('Enter your name');

    currentUser.name = name;
    currentUser.groupId = group;
    currentUser.additionalDetails = details;

    await fetch('/auth/save', {
        method: 'POST',
        body: JSON.stringify(currentUser),
        headers: { 'Content-Type': 'application/json' }
    });
    finishAuth();
};

function finishAuth() {
    localStorage.setItem('currentUser', JSON.stringify(currentUser));
    showApp();
}

function showApp() {
    loginOverlay.classList.add('hidden');
    appContainer.classList.remove('hidden');
    document.getElementById('sidebar-user-name').textContent = currentUser.name;
    loadChatList();
    loadChat(currentChatId);
}

logoutBtn.onclick = () => {
    localStorage.clear();
    location.reload();
};

sidebarToggle.onclick = () => sidebar.classList.toggle('collapsed');

// --- Chat Logic ---

sendBtn.onclick = handleSend;
userInput.onkeydown = (e) => {
    if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); handleSend(); }
};

userInput.oninput = () => {
    userInput.style.height = 'auto';
    userInput.style.height = (userInput.scrollHeight) + 'px';
    sendBtn.classList.toggle('active', userInput.value.trim().length > 0);
};

async function handleSend() {
    const text = userInput.value.trim();
    if (!text) return;

    if (welcomeScreen) welcomeScreen.style.display = 'none';
    addMessage('user', text);
    userInput.value = '';
    userInput.style.height = 'auto';
    sendBtn.classList.remove('active');

    const typing = addTypingIndicator();
    try {
        const res = await fetch('/chat', {
            method: 'POST',
            body: JSON.stringify({ message: text, chatId: currentChatId, userId: currentUser.id }),
            headers: { 'Content-Type': 'application/json' }
        });
        const data = await res.json();
        typing.remove();
        if (data.reply) addMessage('ai', data.reply);
    } catch (e) {
        typing.remove();
        addMessage('ai', 'Lost connection to agent.');
    }
}

function addMessage(sender, text) {
    const div = document.createElement('div');
    div.className = `message ${sender}`;
    
    // Use marked for AI messages to handle headers, lists, code, and images
    let renderedContent;
    if (sender === 'ai') {
        if (typeof marked !== 'undefined') {
            renderedContent = marked.parse(text);
        } else {
            console.error("Marked.js is not loaded!");
            renderedContent = text.replace(/\n/g, '<br>');
        }
    } else {
        renderedContent = text.replace(/\n/g, '<br>');
    }
    
    div.innerHTML = `
        <div class="avatar ${sender}-avatar">${sender === 'user' ? '👤' : '🤖'}</div>
        <div class="message-content">${renderedContent}</div>
    `;
    chatContainer.appendChild(div);
    chatContainer.scrollTop = chatContainer.scrollHeight;
}

function addTypingIndicator() {
    const div = document.createElement('div');
    div.className = 'message ai';
    div.innerHTML = `<div class="avatar ai-avatar">🤖</div><div class="message-content"><div class="typing"><div class="dot"></div><div class="dot"></div><div class="dot"></div></div></div>`;
    chatContainer.appendChild(div);
    chatContainer.scrollTop = chatContainer.scrollHeight;
    return div;
}

async function loadChatList() {
    const res = await fetch(`/chats?userId=${currentUser.id}`);
    const ids = await res.json();
    chatList.innerHTML = '';
    ids.forEach(id => {
        const item = document.createElement('div');
        item.className = 'chat-item' + (id === currentChatId ? ' active' : '');
        item.innerHTML = `💬 ${id}`;
        item.onclick = () => {
            currentChatId = id;
            localStorage.setItem('currentChatId', id);
            chatContainer.innerHTML = '';
            loadChat(id);
            loadChatList();
        };
        chatList.appendChild(item);
    });
}

async function loadChat(id) {
    const res = await fetch(`/history?userId=${currentUser.id}&chatId=${id}`);
    const history = await res.json();
    if (history.length > 0) {
        if (welcomeScreen) welcomeScreen.style.display = 'none';
        history.forEach(m => addMessage(m.sender, m.text));
    }
}

newChatBtn.onclick = () => {
    currentChatId = 'chat_' + Date.now();
    localStorage.setItem('currentChatId', currentChatId);
    chatContainer.innerHTML = '';
    if (welcomeScreen) welcomeScreen.style.display = 'block';
    loadChatList();
};

clearChat.onclick = async () => {
    if (confirm('Delete current chat?')) {
        await fetch('/clear', { 
            method: 'POST', 
            body: JSON.stringify({ userId: currentUser.id, chatId: currentChatId }), 
            headers: { 'Content-Type': 'application/json' } 
        });
        chatContainer.innerHTML = '';
        if (welcomeScreen) welcomeScreen.style.display = 'block';
        loadChatList();
    }
};

voiceToggle.onclick = async () => {
    isVoiceEnabled = !isVoiceEnabled;
    voiceIcon.textContent = isVoiceEnabled ? '🔔' : '🔕';
    await fetch('/voice', { method: 'POST', body: JSON.stringify({ enabled: isVoiceEnabled }), headers: { 'Content-Type': 'application/json' } });
};
