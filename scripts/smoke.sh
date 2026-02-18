#!/bin/bash

set -e  # Exit on any error

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Configuration
BASE_URL="http://localhost:8080"
MAX_WAIT=60  # Maximum seconds to wait for server
WAIT_INTERVAL=2  # Seconds between health checks

# Check if jq is installed
if ! command -v jq &> /dev/null; then
    echo -e "${RED}Error: jq is not installed${NC}"
    echo "Please install jq:"
    echo "  macOS: brew install jq"
    echo "  Linux: sudo apt-get install jq  (or equivalent for your distro)"
    exit 1
fi

echo -e "${YELLOW}Starting smoke tests...${NC}"

# Step 1: Start docker compose
echo -e "${YELLOW}[1/13] Starting Docker Compose...${NC}"
cd "$(dirname "$0")/.." || exit 1
docker compose down -v > /dev/null 2>&1 || true
docker compose up -d --build

# Step 2: Wait for server to be ready
echo -e "${YELLOW}[2/13] Waiting for server to be ready...${NC}"
WAIT_COUNT=0
while [ $WAIT_COUNT -lt $MAX_WAIT ]; do
    if curl -sf "${BASE_URL}/health" > /dev/null 2>&1; then
        echo -e "${GREEN}Server is ready!${NC}"
        break
    fi
    WAIT_COUNT=$((WAIT_COUNT + WAIT_INTERVAL))
    echo "  Waiting... (${WAIT_COUNT}s/${MAX_WAIT}s)"
    sleep $WAIT_INTERVAL
done

if [ $WAIT_COUNT -ge $MAX_WAIT ]; then
    echo -e "${RED}Error: Server did not become ready within ${MAX_WAIT} seconds${NC}"
    docker compose logs server
    exit 1
fi

# Helper function to make API calls
api_call() {
    local method=$1
    local endpoint=$2
    local data=$3
    local token=$4
    local expected_status=${5:-200}
    
    local headers=(-H "Content-Type: application/json")
    if [ -n "$token" ]; then
        headers+=(-H "Authorization: Bearer $token")
    fi
    
    local response
    if [ -n "$data" ]; then
        response=$(curl -s -w "\n%{http_code}" -X "$method" "${BASE_URL}${endpoint}" \
            "${headers[@]}" \
            -d "$data")
    else
        response=$(curl -s -w "\n%{http_code}" -X "$method" "${BASE_URL}${endpoint}" \
            "${headers[@]}")
    fi
    
        local body=$(printf "%s" "$response" | sed '$d')
        local status=$(printf "%s" "$response" | tail -n 1)
    
    if [ "$status" -ne "$expected_status" ]; then
        echo -e "${RED}Failed: ${method} ${endpoint}${NC}"
        echo "  Expected status: $expected_status, got: $status"
        echo "  Response: $body"
        return 1
    fi
    
    echo "$body"
    return 0
}

# Step 3: Register employer
echo -e "${YELLOW}[3/13] Registering employer...${NC}"
EMPLOYER_DATA='{"email":"employer@test.com","password":"password123","role":"employer","company":"test"}'
EMPLOYER_RESPONSE=$(api_call "POST" "/register" "$EMPLOYER_DATA" "" 201)
EMPLOYER_TOKEN=$(echo "$EMPLOYER_RESPONSE" | jq -r '.token')
if [ -z "$EMPLOYER_TOKEN" ] || [ "$EMPLOYER_TOKEN" = "null" ]; then
    echo -e "${RED}Error: Failed to get employer token${NC}"
    echo "Response: $EMPLOYER_RESPONSE"
    exit 1
fi
echo -e "${GREEN}✓ Employer registered, token: ${EMPLOYER_TOKEN:0:20}...${NC}"

# Step 4: Register candidate
echo -e "${YELLOW}[4/13] Registering candidate...${NC}"
CANDIDATE_DATA='{"email":"candidate@test.com","password":"password123","role":"candidate"}'
CANDIDATE_RESPONSE=$(api_call "POST" "/register" "$CANDIDATE_DATA" "" 201)
CANDIDATE_TOKEN=$(echo "$CANDIDATE_RESPONSE" | jq -r '.token')
if [ -z "$CANDIDATE_TOKEN" ] || [ "$CANDIDATE_TOKEN" = "null" ]; then
    echo -e "${RED}Error: Failed to get candidate token${NC}"
    echo "Response: $CANDIDATE_RESPONSE"
    exit 1
fi
echo -e "${GREEN}✓ Candidate registered, token: ${CANDIDATE_TOKEN:0:20}...${NC}"

# Step 5: Employer creates vacancy
echo -e "${YELLOW}[5/13] Employer creating vacancy...${NC}"
VACANCY_DATA='{"title":"Senior Developer","description":"Looking for experienced developer","location":"Moscow","salaryFrom":150000,"salaryTo":250000}'
VACANCY_RESPONSE=$(api_call "POST" "/vacancies" "$VACANCY_DATA" "$EMPLOYER_TOKEN" 201)
VACANCY_ID=$(echo "$VACANCY_RESPONSE" | jq -r '.id')
if [ -z "$VACANCY_ID" ] || [ "$VACANCY_ID" = "null" ]; then
    echo -e "${RED}Error: Failed to create vacancy${NC}"
    echo "Response: $VACANCY_RESPONSE"
    exit 1
fi
echo -e "${GREEN}✓ Vacancy created, ID: $VACANCY_ID${NC}"

# Step 6: Candidate gets all vacancies
echo -e "${YELLOW}[6/13] Candidate getting all vacancies...${NC}"
VACANCIES_RESPONSE=$(api_call "GET" "/vacancies/all" "" "" 200)
VACANCY_COUNT=$(echo "$VACANCIES_RESPONSE" | jq '. | length')
if [ "$VACANCY_COUNT" -lt 1 ]; then
    echo -e "${RED}Error: Expected at least 1 vacancy, got $VACANCY_COUNT${NC}"
    exit 1
fi
echo -e "${GREEN}✓ Found $VACANCY_COUNT vacancy(ies)${NC}"

# Step 7: Candidate searches vacancies
echo -e "${YELLOW}[7/13] Candidate searching vacancies...${NC}"
SEARCH_RESPONSE=$(api_call "GET" "/vacancies/search?query=Developer" "" "" 200)
SEARCH_COUNT=$(echo "$SEARCH_RESPONSE" | jq '. | length')
if [ "$SEARCH_COUNT" -lt 1 ]; then
    echo -e "${RED}Error: Search should return at least 1 result, got $SEARCH_COUNT${NC}"
    exit 1
fi
echo -e "${GREEN}✓ Search returned $SEARCH_COUNT result(s)${NC}"

# Step 8: Candidate creates resume
echo -e "${YELLOW}[8/13] Candidate creating resume...${NC}"
RESUME_DATA='{"fullName":"John Doe","position":"Senior Developer","skills":"Kotlin, Java, Android","experience":"5 years","education":"University","contacts":"john@example.com"}'
RESUME_RESPONSE=$(api_call "POST" "/resumes" "$RESUME_DATA" "$CANDIDATE_TOKEN" 201)
RESUME_ID=$(echo "$RESUME_RESPONSE" | jq -r '.id')
if [ -z "$RESUME_ID" ] || [ "$RESUME_ID" = "null" ]; then
    echo -e "${RED}Error: Failed to create resume${NC}"
    echo "Response: $RESUME_RESPONSE"
    exit 1
fi
echo -e "${GREEN}✓ Resume created, ID: $RESUME_ID${NC}"

# Step 9: Candidate creates application
echo -e "${YELLOW}[9/13] Candidate creating application...${NC}"
APPLICATION_DATA="{\"vacancyId\":\"$VACANCY_ID\",\"resumeId\":\"$RESUME_ID\",\"message\":\"Interested in this position\"}"
APPLICATION_RESPONSE=$(api_call "POST" "/applications" "$APPLICATION_DATA" "$CANDIDATE_TOKEN" 201)
APPLICATION_ID=$(echo "$APPLICATION_RESPONSE" | jq -r '.id')
if [ -z "$APPLICATION_ID" ] || [ "$APPLICATION_ID" = "null" ]; then
    echo -e "${RED}Error: Failed to create application${NC}"
    echo "Response: $APPLICATION_RESPONSE"
    exit 1
fi
echo -e "${GREEN}✓ Application created, ID: $APPLICATION_ID${NC}"

# Step 10: Candidate gets chats
echo -e "${YELLOW}[10/13] Candidate getting chats...${NC}"
CHATS_RESPONSE=$(api_call "GET" "/chats/my" "" "$CANDIDATE_TOKEN" 200)
CHAT_COUNT=$(echo "$CHATS_RESPONSE" | jq '. | length')
if [ "$CHAT_COUNT" -lt 1 ]; then
    echo -e "${RED}Error: Expected at least 1 chat, got $CHAT_COUNT${NC}"
    exit 1
fi
CHAT_ID=$(echo "$CHATS_RESPONSE" | jq -r '.[0].id')
if [ -z "$CHAT_ID" ] || [ "$CHAT_ID" = "null" ]; then
    echo -e "${RED}Error: Failed to get chat ID${NC}"
    exit 1
fi
echo -e "${GREEN}✓ Found $CHAT_COUNT chat(s), using chat ID: $CHAT_ID${NC}"

# Step 11: Candidate sends message
echo -e "${YELLOW}[11/13] Candidate sending message...${NC}"
MESSAGE_DATA='{"text":"Hello, I am interested in this position"}'
MESSAGE_RESPONSE=$(api_call "POST" "/chats/${CHAT_ID}/messages/send" "$MESSAGE_DATA" "$CANDIDATE_TOKEN" 201)
MESSAGE_ID=$(echo "$MESSAGE_RESPONSE" | jq -r '.id')
if [ -z "$MESSAGE_ID" ] || [ "$MESSAGE_ID" = "null" ]; then
    echo -e "${RED}Error: Failed to send message${NC}"
    echo "Response: $MESSAGE_RESPONSE"
    exit 1
fi
echo -e "${GREEN}✓ Message sent, ID: $MESSAGE_ID${NC}"

# Step 12: Candidate gets messages
echo -e "${YELLOW}[12/13] Candidate getting messages...${NC}"
MESSAGES_RESPONSE=$(api_call "GET" "/chats/${CHAT_ID}/messages" "" "$CANDIDATE_TOKEN" 200)
MESSAGE_COUNT=$(echo "$MESSAGES_RESPONSE" | jq '. | length')
if [ "$MESSAGE_COUNT" -lt 1 ]; then
    echo -e "${RED}Error: Expected at least 1 message, got $MESSAGE_COUNT${NC}"
    exit 1
fi
FOUND_MESSAGE=$(echo "$MESSAGES_RESPONSE" | jq ".[] | select(.id == \"$MESSAGE_ID\")")
if [ -z "$FOUND_MESSAGE" ]; then
    echo -e "${RED}Error: Sent message not found in messages list${NC}"
    exit 1
fi
echo -e "${GREEN}✓ Found $MESSAGE_COUNT message(s), sent message is present${NC}"

# Step 13: Test unauthorized access
echo -e "${YELLOW}[13/13] Testing unauthorized access...${NC}"
UNAUTHORIZED_RESPONSE=$(api_call "GET" "/vacancies/my" "" "" 401)
echo -e "${GREEN}✓ Unauthorized access correctly returns 401${NC}"

# All tests passed
echo ""
echo -e "${GREEN}========================================${NC}"
echo -e "${GREEN}All smoke tests passed! ✓${NC}"
echo -e "${GREEN}========================================${NC}"
echo ""

# Optional: Show summary
echo "Summary:"
echo "  - Employer registered and created vacancy"
echo "  - Candidate registered, created resume, and applied"
echo "  - Chat created and message sent"
echo "  - All API endpoints working correctly"
echo ""
